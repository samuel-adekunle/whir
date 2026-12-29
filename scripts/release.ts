#!/usr/bin/env bun
// Local release pipeline. Runs on samuel-dell inside `nix develop`; signing keys never reach CI.
//
//   bun scripts/release.ts --stage-only   build, verify, sign, stage F-Droid repo and site
//   bun scripts/release.ts                stage, then push, GitHub Release, and Cloudflare deploy
import {
  chmodSync,
  cpSync,
  existsSync,
  mkdirSync,
  mkdtempSync,
  readFileSync,
  rmSync,
  statSync,
  writeFileSync,
} from "node:fs";
import { homedir, tmpdir } from "node:os";
import { basename, join, resolve } from "node:path";
import { certSha256, KEY_SPECS, keysDir, PASSWORDS_FILE } from "./keys.ts";
import { renderFdroidConfig } from "./lib/fdroid.ts";
import { renderSha256Sums, sha256File } from "./lib/sha.ts";
import { capture, run } from "./lib/shell.ts";
import { droidifyLink, renderTemplate } from "./lib/site.ts";
import { versionFromGradleProperties } from "./lib/version.ts";
import { checkSignatureSchemes, verifyApk } from "./verify_apk.ts";

const REPO_ROOT = resolve(import.meta.dir, "..");
const APPLICATION_ID = "com.samueladekunle.whir";
const SITE_HOST = "whir.samuel-adekunle.software";
const REPO_URL = `https://${SITE_HOST}/fdroid/repo`;
const FDROID_BRANCH = "fdroid-repo";
const UNPUBLISHED_REPO_ENTRIES: ReadonlySet<string> = new Set([
  "status",
  "index.html",
  "index.css",
  "index.png",
  "index.jar",
  "index.xml",
]);
const RELEASE_KEY = KEY_SPECS[0];
const FDROID_KEY = KEY_SPECS[1];

function fail(message: string): never {
  console.error(`release: ${message}`);
  process.exit(1);
}

function parseEnvFile(path: string): Record<string, string> {
  const out: Record<string, string> = {};
  for (const line of readFileSync(path, "utf8").split(/\r?\n/)) {
    const index = line.indexOf("=");
    if (index > 0) out[line.slice(0, index)] = line.slice(index + 1);
  }
  return out;
}

function requireMode0600(path: string): void {
  if ((statSync(path).mode & 0o077) !== 0) fail(`${path} must not be readable by group or others`);
}

function git(...args: string[]): string {
  return capture("git", args, { cwd: REPO_ROOT }).trim();
}

function sdkTool(name: string): string {
  const sdk = process.env.ANDROID_HOME;
  if (!sdk) fail("ANDROID_HOME is not set; run inside `nix develop`");
  return join(sdk, "build-tools", "37.0.0", name);
}

function main(): void {
  if (!RELEASE_KEY || !FDROID_KEY) fail("key specs are missing");
  const stageOnly = process.argv.includes("--stage-only");
  const allowUnsignedTag = process.argv.includes("--allow-unsigned-tag");

  const version = versionFromGradleProperties(
    readFileSync(join(REPO_ROOT, "gradle.properties"), "utf8"),
  );
  const tag = `v${version.name}`;
  const apkName = `whir-${tag}.apk`;

  console.log(`== Preflight for ${tag} (versionCode ${version.code})`);
  if (git("status", "--porcelain") !== "") fail("working tree is not clean");
  if (git("rev-list", "-n", "1", tag) !== git("rev-parse", "HEAD")) {
    fail(`${tag} does not point at HEAD`);
  }
  if (!allowUnsignedTag) {
    capture("git", ["tag", "-v", tag], { cwd: REPO_ROOT });
  }
  const changelog = join(
    REPO_ROOT,
    "fastlane/metadata/android/en-US/changelogs",
    `${version.code}.txt`,
  );
  if (!existsSync(changelog) || readFileSync(changelog, "utf8").trim() === "") {
    fail(`missing changelog ${changelog}`);
  }
  if (!readFileSync(join(REPO_ROOT, "CHANGELOG.md"), "utf8").includes(`## ${version.name}`)) {
    fail(`CHANGELOG.md has no section for ${version.name}`);
  }
  const keys = keysDir();
  const passwordsPath = join(keys, PASSWORDS_FILE);
  for (const path of [passwordsPath, join(keys, RELEASE_KEY.file), join(keys, FDROID_KEY.file)]) {
    if (!existsSync(path)) fail(`missing key material: ${path}`);
    requireMode0600(path);
  }
  const passwords = parseEnvFile(passwordsPath);
  const releasePass = passwords[RELEASE_KEY.envVar];
  const fdroidPass = passwords[FDROID_KEY.envVar];
  if (!releasePass || !fdroidPass) fail("passwords.env is incomplete");
  const expectedApkCert = readFileSync(join(REPO_ROOT, "signing/apk-cert.sha256"), "utf8").trim();
  const expectedRepoCert = readFileSync(
    join(REPO_ROOT, "signing/fdroid-repo-cert.sha256"),
    "utf8",
  ).trim();
  if (certSha256(join(keys, FDROID_KEY.file), FDROID_KEY.alias, fdroidPass) !== expectedRepoCert) {
    fail("F-Droid repo key does not match signing/fdroid-repo-cert.sha256");
  }

  console.log("== Build the unsigned release APK");
  const unsigned = join(REPO_ROOT, "app/build/outputs/apk/release/app-release-unsigned.apk");
  run(
    "./gradlew",
    ["--console=plain", "--no-build-cache", "--no-daemon", "clean", ":app:assembleRelease"],
    {
      cwd: REPO_ROOT,
    },
  );
  const unsignedProblems = verifyApk(unsigned, sdkTool("aapt2"));
  if (unsignedProblems.length > 0)
    fail(`unsigned APK failed the gate:\n${unsignedProblems.join("\n")}`);

  console.log("== Reproducibility: rebuild from a clean clone and compare bytes");
  const scratch = mkdtempSync(join(tmpdir(), "whir-repro-"));
  try {
    run("git", ["clone", "--quiet", REPO_ROOT, join(scratch, "clone")]);
    run("git", ["checkout", "--quiet", tag], { cwd: join(scratch, "clone") });
    run(
      "./gradlew",
      ["--console=plain", "--no-build-cache", "--no-daemon", ":app:assembleRelease"],
      {
        cwd: join(scratch, "clone"),
      },
    );
    const rebuilt = join(scratch, "clone/app/build/outputs/apk/release/app-release-unsigned.apk");
    if (sha256File(unsigned) !== sha256File(rebuilt)) {
      fail("rebuild differs from the first build; the release is not reproducible");
    }
  } finally {
    rmSync(scratch, { recursive: true, force: true });
  }

  console.log("== Sign with APK Signature Scheme v2 + v3");
  const stage = join(REPO_ROOT, "release-staging");
  rmSync(stage, { recursive: true, force: true });
  mkdirSync(stage, { recursive: true });
  const signed = join(stage, apkName);
  run(
    sdkTool("apksigner"),
    [
      "sign",
      "--ks",
      join(keys, RELEASE_KEY.file),
      "--ks-key-alias",
      RELEASE_KEY.alias,
      "--ks-pass",
      `env:${RELEASE_KEY.envVar}`,
      "--key-pass",
      `env:${RELEASE_KEY.envVar}`,
      "--v1-signing-enabled",
      "false",
      "--v2-signing-enabled",
      "true",
      "--v3-signing-enabled",
      "true",
      "--v4-signing-enabled",
      "false",
      "--min-sdk-version",
      "31",
      "--out",
      signed,
      unsigned,
    ],
    { env: { [RELEASE_KEY.envVar]: releasePass } },
  );
  const verification = capture(sdkTool("apksigner"), [
    "verify",
    "--verbose",
    "--print-certs",
    "--min-sdk-version",
    "31",
    signed,
  ]);
  const signerCert =
    /(?:Signer #1 certificate|V3\.\d Signer: certificate) SHA-256 digest:\s*([0-9a-f]{64})/i.exec(
      verification,
    )?.[1];
  if (signerCert?.toLowerCase() !== expectedApkCert) {
    fail(`APK signer ${signerCert} does not match signing/apk-cert.sha256`);
  }
  const schemeProblems = checkSignatureSchemes(readFileSync(signed));
  if (schemeProblems.length > 0) fail(schemeProblems.join("; "));
  const signedProblems = verifyApk(signed, sdkTool("aapt2"));
  if (signedProblems.length > 0) fail(`signed APK failed the gate:\n${signedProblems.join("\n")}`);
  writeFileSync(
    join(stage, "SHA256SUMS"),
    renderSha256Sums([{ name: apkName, sha256: sha256File(signed) }]),
  );

  console.log("== Stage the F-Droid repository");
  const fdroidDir = process.env.WHIR_FDROID_DIR ?? join(homedir(), ".local/share/whir/fdroid");
  stageFdroidRepo({
    fdroidDir,
    keys,
    fdroidPass,
    signed,
    apkName,
    versionName: version.name,
    versionCode: version.code,
  });
  const repoFingerprint = expectedRepoCert.toUpperCase();

  console.log("== Render the landing page");
  const link = droidifyLink(REPO_URL, repoFingerprint);
  const publicDir = join(REPO_ROOT, "site/public");
  writeFileSync(
    join(publicDir, "index.html"),
    renderTemplate(readFileSync(join(REPO_ROOT, "site/index.template.html"), "utf8"), {
      APK_FILE: apkName,
      VERSION: version.name,
      REPO_URL,
      REPO_FINGERPRINT: repoFingerprint,
      APK_CERT_SHA256: expectedApkCert.toUpperCase(),
      DROIDIFY_LINK: link,
    }),
  );
  run("qrencode", ["-t", "SVG", "-m", "2", "-o", join(publicDir, "qr.svg"), link]);
  rmSync(join(publicDir, "fdroid"), { recursive: true, force: true });
  mkdirSync(join(publicDir, "fdroid"), { recursive: true });
  cpSync(join(fdroidDir, "repo"), join(publicDir, "fdroid/repo"), {
    recursive: true,
    filter: (source) => !UNPUBLISHED_REPO_ENTRIES.has(basename(source)),
  });

  if (stageOnly) {
    console.log(`Staged ${tag}. Skipping publish (--stage-only).`);
    return;
  }

  console.log("== Publish");
  run("git", ["push", "origin", "main", tag], { cwd: REPO_ROOT });
  const notes = readFileSync(changelog, "utf8");
  const notesPath = join(stage, "RELEASE_NOTES.txt");
  writeFileSync(notesPath, notes);
  run(
    "gh",
    [
      "release",
      "create",
      tag,
      signed,
      join(stage, "SHA256SUMS"),
      "--title",
      `Whir ${version.name}`,
      "--notes-file",
      notesPath,
      ...(version.major === 0 ? ["--prerelease"] : []),
    ],
    { cwd: REPO_ROOT },
  );
  run("git", ["push", "origin", FDROID_BRANCH], { cwd: fdroidDir });
  run("bunx", ["wrangler", "deploy", "--config", "site/wrangler.jsonc"], { cwd: REPO_ROOT });
  console.log(`Published ${tag} at https://${SITE_HOST}/`);
}

interface StageInput {
  fdroidDir: string;
  keys: string;
  fdroidPass: string;
  signed: string;
  apkName: string;
  versionName: string;
  versionCode: number;
}

function stageFdroidRepo(input: StageInput): void {
  const { fdroidDir } = input;
  if (!existsSync(fdroidDir)) {
    mkdirSync(join(fdroidDir, ".."), { recursive: true });
    const hasBranch =
      capture("git", ["branch", "--list", FDROID_BRANCH], { cwd: REPO_ROOT }).trim() !== "";
    if (hasBranch) {
      run("git", ["worktree", "add", fdroidDir, FDROID_BRANCH], { cwd: REPO_ROOT });
    } else {
      run("git", ["worktree", "add", "--orphan", "-b", FDROID_BRANCH, fdroidDir], {
        cwd: REPO_ROOT,
      });
    }
  }
  mkdirSync(join(fdroidDir, "repo"), { recursive: true });
  mkdirSync(join(fdroidDir, "metadata"), { recursive: true });

  const fastlane = join(REPO_ROOT, "fastlane/metadata/android/en-US");
  const localized = join(fdroidDir, "metadata", APPLICATION_ID, "en-US");
  rmSync(join(fdroidDir, "metadata", APPLICATION_ID), { recursive: true, force: true });
  mkdirSync(localized, { recursive: true });
  for (const file of ["title.txt", "short_description.txt", "full_description.txt"]) {
    cpSync(join(fastlane, file), join(localized, file));
  }
  cpSync(join(fastlane, "changelogs"), join(localized, "changelogs"), { recursive: true });
  cpSync(join(fastlane, "images/icon.png"), join(localized, "icon.png"));
  if (existsSync(join(fastlane, "images/phoneScreenshots"))) {
    cpSync(join(fastlane, "images/phoneScreenshots"), join(localized, "phoneScreenshots"), {
      recursive: true,
    });
  }
  cpSync(
    join(REPO_ROOT, "metadata", `${APPLICATION_ID}.yml`),
    join(fdroidDir, "metadata", `${APPLICATION_ID}.yml`),
  );
  cpSync(join(fastlane, "images/icon.png"), join(fdroidDir, "icon.png"));
  writeFileSync(
    join(fdroidDir, "config.yml"),
    renderFdroidConfig({
      repoUrl: REPO_URL,
      keystorePath: join(input.keys, FDROID_KEY_FILE),
      keyAlias: FDROID_KEY_ALIAS,
      passwordEnvVar: FDROID_KEY_ENV,
      archiveOlder: 3,
    }),
  );
  chmodSync(join(fdroidDir, "config.yml"), 0o600);
  writeFileSync(
    join(fdroidDir, ".gitignore"),
    [
      "config.yml",
      "tmp/",
      "srclibs/",
      "unsigned/",
      "*.p12",
      "*.jks",
      "*.pass",
      ...[...UNPUBLISHED_REPO_ENTRIES].map((entry) => `repo/${entry}`),
      "",
    ].join("\n"),
  );

  cpSync(input.signed, join(fdroidDir, "repo", input.apkName));
  run("fdroid", ["update", "--verbose"], {
    cwd: fdroidDir,
    env: { [FDROID_KEY_ENV]: input.fdroidPass },
  });

  // Untrack any previously committed config.yml from earlier pre-release runs.
  run("git", ["rm", "--cached", "--ignore-unmatch", "config.yml"], { cwd: fdroidDir });
  run("git", ["add", "-A"], { cwd: fdroidDir });
  if (capture("git", ["status", "--porcelain"], { cwd: fdroidDir }).trim() !== "") {
    run("git", ["commit", "--quiet", "-m", `Release ${input.versionName}`], { cwd: fdroidDir });
  }
}

const FDROID_KEY_FILE = FDROID_KEY?.file ?? "";
const FDROID_KEY_ALIAS = FDROID_KEY?.alias ?? "";
const FDROID_KEY_ENV = FDROID_KEY?.envVar ?? "";

if (import.meta.main) main();
