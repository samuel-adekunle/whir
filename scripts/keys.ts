#!/usr/bin/env bun
// One-time creation of the two signing keystores. Secrets never leave ~/.config/whir/keys.
import { spawnSync } from "node:child_process";
import { randomBytes } from "node:crypto";
import { chmodSync, existsSync, mkdirSync, writeFileSync } from "node:fs";
import { homedir } from "node:os";
import { join } from "node:path";

export interface KeySpec {
  file: string;
  alias: string;
  envVar: string;
  commonName: string;
}

export const KEY_SPECS: readonly KeySpec[] = [
  {
    file: "release.p12",
    alias: "whir-release",
    envVar: "WHIR_RELEASE_STORE_PASS",
    commonName: "Whir Release",
  },
  {
    file: "fdroid-repo.p12",
    alias: "whir-fdroid-repo",
    envVar: "WHIR_FDROID_STORE_PASS",
    commonName: "Whir F-Droid Repo",
  },
];

export const PASSWORDS_FILE = "passwords.env";

export function keysDir(env: NodeJS.ProcessEnv = process.env): string {
  return env.WHIR_KEYS_DIR ?? join(homedir(), ".config", "whir", "keys");
}

export function generatePassword(): string {
  return randomBytes(24).toString("base64url");
}

export function buildKeytoolArgs(spec: KeySpec, keystorePath: string): string[] {
  return [
    "-genkeypair",
    "-keystore",
    keystorePath,
    "-storetype",
    "PKCS12",
    "-alias",
    spec.alias,
    "-keyalg",
    "RSA",
    "-keysize",
    "4096",
    "-sigalg",
    "SHA256withRSA",
    "-validity",
    "36500",
    "-dname",
    `CN=${spec.commonName}, O=Samuel Adekunle`,
    "-storepass:env",
    "WHIR_KEYTOOL_PASS",
    "-keypass:env",
    "WHIR_KEYTOOL_PASS",
  ];
}

export function renderPasswordsEnv(passwords: Record<string, string>): string {
  return `${Object.entries(passwords)
    .map(([name, value]) => `${name}=${value}`)
    .join("\n")}\n`;
}

export function certSha256(keystorePath: string, alias: string, password: string): string {
  const result = spawnSync(
    "keytool",
    [
      "-list",
      "-v",
      "-keystore",
      keystorePath,
      "-alias",
      alias,
      "-storepass:env",
      "WHIR_KEYTOOL_PASS",
    ],
    { encoding: "utf8", env: { ...process.env, WHIR_KEYTOOL_PASS: password } },
  );
  if (result.status !== 0) throw new Error(`keytool -list failed for ${keystorePath}`);
  const match = /SHA256:\s*([0-9A-F:]{95})/i.exec(result.stdout);
  if (!match?.[1]) throw new Error(`no SHA256 fingerprint found for ${keystorePath}`);
  return match[1].replaceAll(":", "").toLowerCase();
}

if (import.meta.main) {
  const dir = keysDir();
  mkdirSync(dir, { recursive: true, mode: 0o700 });
  chmodSync(dir, 0o700);

  const existing = KEY_SPECS.filter((spec) => existsSync(join(dir, spec.file)));
  if (existing.length > 0 || existsSync(join(dir, PASSWORDS_FILE))) {
    console.error(`Refusing to overwrite existing key material in ${dir}`);
    process.exit(1);
  }

  const passwords: Record<string, string> = {};
  for (const spec of KEY_SPECS) {
    const password = generatePassword();
    passwords[spec.envVar] = password;
    const path = join(dir, spec.file);
    const result = spawnSync("keytool", buildKeytoolArgs(spec, path), {
      stdio: ["ignore", "ignore", "inherit"],
      env: { ...process.env, WHIR_KEYTOOL_PASS: password },
    });
    if (result.status !== 0) {
      console.error(`keytool failed for ${spec.file}`);
      process.exit(1);
    }
    chmodSync(path, 0o600);
  }
  const passwordsPath = join(dir, PASSWORDS_FILE);
  writeFileSync(passwordsPath, renderPasswordsEnv(passwords), { mode: 0o600 });
  chmodSync(passwordsPath, 0o600);

  for (const spec of KEY_SPECS) {
    const password = passwords[spec.envVar] ?? "";
    console.log(`${spec.file}: SHA-256 ${certSha256(join(dir, spec.file), spec.alias, password)}`);
  }
  console.log(`Key material written to ${dir} (mode 0600). Back it up off-host before publishing.`);
}
