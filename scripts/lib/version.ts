export interface Version {
  name: string;
  code: number;
  major: number;
  minor: number;
  patch: number;
}

export function versionCodeFor(major: number, minor: number, patch: number): number {
  for (const part of [major, minor, patch]) {
    if (!Number.isInteger(part) || part < 0 || part > 99) {
      throw new Error(`version parts must be integers from 0 to 99, got ${part}`);
    }
  }
  return major * 10_000 + minor * 100 + patch;
}

export function parseVersion(name: string): Version {
  const match = /^(\d+)\.(\d+)\.(\d+)$/.exec(name.trim());
  if (!match) throw new Error(`version must be MAJOR.MINOR.PATCH, got "${name}"`);
  const [major, minor, patch] = [Number(match[1]), Number(match[2]), Number(match[3])];
  return { name: name.trim(), code: versionCodeFor(major, minor, patch), major, minor, patch };
}

export function versionFromGradleProperties(properties: string): Version {
  const line = properties.split(/\r?\n/).find((entry) => entry.startsWith("whir.version="));
  if (!line) throw new Error("whir.version is missing from gradle.properties");
  return parseVersion(line.slice("whir.version=".length));
}
