#!/usr/bin/env bun
// Release-APK privacy and hygiene gate. Pure parsers are exported for unit tests.
import { spawnSync } from "node:child_process";
import { readFileSync, statSync } from "node:fs";

export const MAX_APK_BYTES = 4 * 1024 * 1024;
export const APPLICATION_ID = "com.samueladekunle.whir";

export const ALLOWED_PERMISSIONS: ReadonlyMap<string, { maxSdkVersion?: number }> = new Map([
  ["android.permission.VIBRATE", {}],
  ["android.permission.POST_NOTIFICATIONS", {}],
  ["android.permission.USE_EXACT_ALARM", {}],
  ["android.permission.SCHEDULE_EXACT_ALARM", { maxSdkVersion: 32 }],
  ["android.permission.RECEIVE_BOOT_COMPLETED", {}],
  ["android.permission.FOREGROUND_SERVICE", {}],
  ["android.permission.POST_PROMOTED_NOTIFICATIONS", {}],
  [`${APPLICATION_ID}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, {}],
]);

export const FORBIDDEN_PERMISSIONS: readonly string[] = [
  "android.permission.INTERNET",
  "android.permission.ACCESS_NETWORK_STATE",
  "android.permission.WAKE_LOCK",
  "android.permission.FOREGROUND_SERVICE_SPECIAL_USE",
];

export const EXPORTED_COMPONENT_ALLOWLIST: ReadonlySet<string> = new Set([
  `${APPLICATION_ID}.MainActivity`,
]);

export const FORBIDDEN_APK_ENTRIES: readonly string[] = [
  "assets/dexopt/baseline.prof",
  "assets/dexopt/baseline.profm",
];

const DEPENDENCY_INFO_BLOCK_ID = 0x504b4453;
const V2_SIGNATURE_BLOCK_ID = 0x7109871a;
const V3_SIGNATURE_BLOCK_ID = 0xf05368c0;
const APK_SIG_BLOCK_MAGIC = "APK Sig Block 42";

export interface DeclaredPermission {
  name: string;
  maxSdkVersion: number | undefined;
}

export interface ManifestComponent {
  kind: string;
  name: string;
  exported: boolean | undefined;
}

export function parsePermissions(aapt2Output: string): DeclaredPermission[] {
  const found: DeclaredPermission[] = [];
  for (const line of aapt2Output.split(/\r?\n/)) {
    const match =
      /^uses-permission(?:-sdk-23)?:\s+name='([^']+)'(?:\s+maxSdkVersion='(\d+)')?/.exec(
        line.trim(),
      );
    if (match?.[1]) {
      found.push({
        name: match[1],
        maxSdkVersion: match[2] === undefined ? undefined : Number(match[2]),
      });
    }
  }
  return found;
}

export function checkPermissions(declared: readonly DeclaredPermission[]): string[] {
  const problems: string[] = [];
  for (const permission of declared) {
    if (FORBIDDEN_PERMISSIONS.includes(permission.name)) {
      problems.push(`forbidden permission declared: ${permission.name}`);
      continue;
    }
    const rule = ALLOWED_PERMISSIONS.get(permission.name);
    if (!rule) {
      problems.push(`permission outside the allowlist: ${permission.name}`);
      continue;
    }
    if (rule.maxSdkVersion !== undefined && permission.maxSdkVersion !== rule.maxSdkVersion) {
      problems.push(
        `${permission.name} must declare maxSdkVersion=${rule.maxSdkVersion}, found ${permission.maxSdkVersion ?? "none"}`,
      );
    }
  }
  return problems;
}

const COMPONENT_KINDS = new Set(["activity", "activity-alias", "service", "receiver", "provider"]);

export function parseManifestComponents(xmlTree: string): ManifestComponent[] {
  const components: ManifestComponent[] = [];
  let current: {
    kind: string;
    indent: number;
    name: string;
    exported: boolean | undefined;
  } | null = null;
  const flush = () => {
    if (current) {
      components.push({
        kind: current.kind,
        name: current.name,
        exported: current.exported,
      });
      current = null;
    }
  };
  for (const rawLine of xmlTree.split(/\r?\n/)) {
    const element = /^(\s*)E:\s+([\w-]+)/.exec(rawLine);
    if (element) {
      const indent = (element[1] ?? "").length;
      const kind = element[2] ?? "";
      if (current && indent <= (current as { indent: number }).indent) {
        flush();
      }
      if (!current && COMPONENT_KINDS.has(kind)) {
        current = { kind, indent, name: "", exported: undefined };
      }
      continue;
    }
    if (!current) continue;
    const nameAttr =
      /A:\s+http:\/\/schemas\.android\.com\/apk\/res\/android:name\(.*?\)="([^"]+)"/.exec(rawLine);
    if (nameAttr?.[1] && current.name === "") {
      current.name = nameAttr[1];
      continue;
    }
    const exportedAttr =
      /A:\s+http:\/\/schemas\.android\.com\/apk\/res\/android:exported\(.*?\)=(true|false)/.exec(
        rawLine,
      );
    if (exportedAttr) {
      current.exported = exportedAttr[1] === "true";
    }
  }
  flush();
  return components;
}

export function checkExportedComponents(components: readonly ManifestComponent[]): string[] {
  const problems: string[] = [];
  for (const component of components) {
    if (component.exported === true && !EXPORTED_COMPONENT_ALLOWLIST.has(component.name)) {
      problems.push(`exported ${component.kind} outside the allowlist: ${component.name}`);
    }
  }
  for (const allowed of EXPORTED_COMPONENT_ALLOWLIST) {
    const match = components.find((component) => component.name === allowed);
    if (match && match.exported !== true) {
      problems.push(`allowlisted component must be exported: ${allowed}`);
    }
  }
  return problems;
}

export function checkApkEntries(entries: readonly string[]): string[] {
  return FORBIDDEN_APK_ENTRIES.filter((entry) => entries.includes(entry)).map(
    (entry) => `APK contains forbidden entry: ${entry}`,
  );
}

export function listSigningBlockIds(apk: Uint8Array): number[] {
  const view = new DataView(apk.buffer, apk.byteOffset, apk.byteLength);
  let eocd = -1;
  for (let i = apk.byteLength - 22; i >= Math.max(0, apk.byteLength - 22 - 0xffff); i--) {
    if (view.getUint32(i, true) === 0x06054b50) {
      eocd = i;
      break;
    }
  }
  if (eocd < 0) throw new Error("not a ZIP archive: EOCD record not found");
  const centralDirectoryOffset = view.getUint32(eocd + 16, true);
  if (centralDirectoryOffset < 24) return [];
  const magicStart = centralDirectoryOffset - 16;
  const magic = new TextDecoder().decode(apk.subarray(magicStart, centralDirectoryOffset));
  if (magic !== APK_SIG_BLOCK_MAGIC) return [];
  const blockSize = Number(view.getBigUint64(magicStart - 8, true));
  const blockStart = centralDirectoryOffset - blockSize - 8;
  let cursor = blockStart + 8;
  const pairsEnd = magicStart - 8;
  const ids: number[] = [];
  while (cursor < pairsEnd) {
    const pairLength = Number(view.getBigUint64(cursor, true));
    ids.push(view.getUint32(cursor + 8, true));
    cursor += 8 + pairLength;
  }
  return ids;
}

export function checkSigningBlock(apk: Uint8Array): string[] {
  const ids = listSigningBlockIds(apk);
  return ids.includes(DEPENDENCY_INFO_BLOCK_ID)
    ? ["APK signing block contains the Google dependency-info block"]
    : [];
}

export function checkSignatureSchemes(apk: Uint8Array): string[] {
  const ids = listSigningBlockIds(apk);
  const problems: string[] = [];
  if (!ids.includes(V2_SIGNATURE_BLOCK_ID)) problems.push("APK is missing the v2 signature block");
  if (!ids.includes(V3_SIGNATURE_BLOCK_ID)) problems.push("APK is missing the v3 signature block");
  return problems;
}

function run(command: string, args: readonly string[]): string {
  const result = spawnSync(command, args, { encoding: "utf8", maxBuffer: 64 * 1024 * 1024 });
  if (result.error) throw result.error;
  if (result.status !== 0) {
    throw new Error(`${command} ${args.join(" ")} failed: ${result.stderr || result.stdout}`);
  }
  return result.stdout;
}

export function verifyApk(apkPath: string, aapt2 = "aapt2"): string[] {
  const problems: string[] = [];
  const size = statSync(apkPath).size;
  if (size > MAX_APK_BYTES) {
    problems.push(`APK is ${size} bytes, over the ${MAX_APK_BYTES} byte budget`);
  }
  problems.push(
    ...checkPermissions(parsePermissions(run(aapt2, ["dump", "permissions", apkPath]))),
  );
  problems.push(
    ...checkExportedComponents(
      parseManifestComponents(
        run(aapt2, ["dump", "xmltree", "--file", "AndroidManifest.xml", apkPath]),
      ),
    ),
  );
  const entries = run("unzip", ["-Z1", apkPath]).split(/\r?\n/).filter(Boolean);
  problems.push(...checkApkEntries(entries));
  problems.push(...checkSigningBlock(readFileSync(apkPath)));
  return problems;
}

if (import.meta.main) {
  const apkPath = process.argv[2];
  if (!apkPath) {
    console.error("usage: verify_apk.ts <apk> [aapt2]");
    process.exit(2);
  }
  const problems = verifyApk(apkPath, process.argv[3] ?? "aapt2");
  if (problems.length > 0) {
    for (const problem of problems) console.error(`FAIL: ${problem}`);
    process.exit(1);
  }
  console.log(`OK: ${apkPath} passes the Whir privacy and hygiene gate`);
}
