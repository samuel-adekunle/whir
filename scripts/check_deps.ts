#!/usr/bin/env bun
// Dependency denylist: Whir must stay free of Google Play Services and Firebase.
import { spawnSync } from "node:child_process";

export const DENIED_DEPENDENCY_PREFIXES: readonly string[] = [
  "com.google.android.gms",
  "com.google.firebase",
  "com.google.android.play",
  "com.google.android.datatransport",
];

export function findDeniedDependencies(gradleDependencyTree: string): string[] {
  const hits = new Set<string>();
  for (const line of gradleDependencyTree.split(/\r?\n/)) {
    for (const prefix of DENIED_DEPENDENCY_PREFIXES) {
      if (line.includes(`${prefix}:`)) hits.add(line.trim());
    }
  }
  return [...hits].sort();
}

if (import.meta.main) {
  const result = spawnSync(
    "./gradlew",
    ["--quiet", ":app:dependencies", "--configuration", "releaseRuntimeClasspath"],
    { encoding: "utf8", maxBuffer: 64 * 1024 * 1024 },
  );
  if (result.error || result.status !== 0) {
    console.error(result.stderr || String(result.error));
    process.exit(2);
  }
  const hits = findDeniedDependencies(result.stdout);
  if (hits.length > 0) {
    for (const hit of hits) console.error(`FAIL: denied dependency: ${hit}`);
    process.exit(1);
  }
  console.log("OK: releaseRuntimeClasspath has no Google Play Services, Firebase, or Play Core");
}
