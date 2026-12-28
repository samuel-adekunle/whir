import { describe, expect, test } from "bun:test";
import { renderFdroidConfig } from "./fdroid.ts";
import { renderSha256Sums } from "./sha.ts";
import { droidifyLink, escapeHtml, renderTemplate } from "./site.ts";
import { parseVersion, versionCodeFor, versionFromGradleProperties } from "./version.ts";

describe("version", () => {
  test("derives versionCode from MAJOR.MINOR.PATCH", () => {
    expect(versionCodeFor(0, 1, 0)).toBe(100);
    expect(versionCodeFor(1, 0, 0)).toBe(10000);
    expect(versionCodeFor(1, 12, 3)).toBe(11203);
  });

  test("rejects malformed versions", () => {
    expect(() => parseVersion("1.0")).toThrow();
    expect(() => parseVersion("1.0.100")).toThrow();
  });

  test("reads gradle.properties", () => {
    expect(versionFromGradleProperties("# c\nwhir.version=0.2.5\n").code).toBe(205);
    expect(() => versionFromGradleProperties("x=1")).toThrow();
  });
});

describe("site rendering", () => {
  const values = {
    APK_FILE: "whir-v0.1.0.apk",
    VERSION: "0.1.0",
    REPO_URL: "https://whir.example/fdroid/repo",
    REPO_FINGERPRINT: "AB12",
    APK_CERT_SHA256: "cd34",
    DROIDIFY_LINK: "fdroidrepos://whir.example/fdroid/repo?fingerprint=AB12",
  };

  test("fills every placeholder and escapes values", () => {
    const out = renderTemplate("{{VERSION}} {{APK_FILE}} {{REPO_URL}}", {
      ...values,
      VERSION: "<0.1.0>",
    });
    expect(out).toBe("&lt;0.1.0&gt; whir-v0.1.0.apk https://whir.example/fdroid/repo");
  });

  test("fails on a placeholder without a value", () => {
    expect(() => renderTemplate("{{NOPE}}", values)).toThrow();
  });

  test("builds the Droid-ify deep link", () => {
    expect(droidifyLink("https://whir.example/fdroid/repo", "ab12")).toBe(
      "fdroidrepos://whir.example/fdroid/repo?fingerprint=AB12",
    );
    expect(() => droidifyLink("http://whir.example/fdroid/repo", "ab12")).toThrow();
  });

  test("escapes html", () => {
    expect(escapeHtml(`<a href="x">&</a>`)).toBe("&lt;a href=&quot;x&quot;&gt;&amp;&lt;/a&gt;");
  });
});

describe("fdroid config", () => {
  test("reads passwords from the environment, never inline", () => {
    const config = renderFdroidConfig({
      repoUrl: "https://whir.example/fdroid/repo",
      keystorePath: "/keys/fdroid-repo.p12",
      keyAlias: "whir-fdroid-repo",
      passwordEnvVar: "WHIR_FDROID_STORE_PASS",
      archiveOlder: 3,
    });
    expect(config).toContain("keystorepass: {env: WHIR_FDROID_STORE_PASS}");
    expect(config).toContain("archive_older: 3");
    expect(config).not.toMatch(/pass:\s+[^{]/);
  });
});

describe("sha256sums", () => {
  test("renders coreutils format", () => {
    expect(renderSha256Sums([{ name: "a.apk", sha256: "ff" }])).toBe("ff  a.apk\n");
  });
});
