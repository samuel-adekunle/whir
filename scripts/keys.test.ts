import { describe, expect, test } from "bun:test";
import { buildKeytoolArgs, generatePassword, KEY_SPECS, renderPasswordsEnv } from "./keys.ts";

describe("key generation", () => {
  test("keytool arguments never contain the password value", () => {
    const [spec] = KEY_SPECS;
    if (!spec) throw new Error("missing spec");
    const args = buildKeytoolArgs(spec, "/tmp/release.p12");
    expect(args).toContain("PKCS12");
    expect(args).toContain("4096");
    expect(args.join(" ")).toContain("-storepass:env WHIR_KEYTOOL_PASS");
    expect(args.join(" ")).not.toMatch(/-storepass(?!:env)/);
  });

  test("passwords are long, distinct, and url safe", () => {
    const a = generatePassword();
    const b = generatePassword();
    expect(a).not.toEqual(b);
    expect(a.length).toBeGreaterThanOrEqual(32);
    expect(a).toMatch(/^[A-Za-z0-9_-]+$/);
  });

  test("renders an env file", () => {
    expect(renderPasswordsEnv({ A: "x", B: "y" })).toEqual("A=x\nB=y\n");
  });

  test("two specs with distinct files, aliases, and env vars", () => {
    expect(new Set(KEY_SPECS.map((spec) => spec.file)).size).toBe(2);
    expect(new Set(KEY_SPECS.map((spec) => spec.alias)).size).toBe(2);
    expect(new Set(KEY_SPECS.map((spec) => spec.envVar)).size).toBe(2);
  });
});
