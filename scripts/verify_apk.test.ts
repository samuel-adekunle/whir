import { describe, expect, test } from "bun:test";
import {
  checkApkEntries,
  checkExportedComponents,
  checkPermissions,
  checkSignatureSchemes,
  checkSigningBlock,
  listSigningBlockIds,
  parseManifestComponents,
  parsePermissions,
} from "./verify_apk.ts";

const PERMISSIONS_OK = `package: com.samueladekunle.whir
uses-permission: name='android.permission.VIBRATE'
uses-permission: name='android.permission.SCHEDULE_EXACT_ALARM' maxSdkVersion='32'
uses-permission: name='com.samueladekunle.whir.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION'
`;

describe("permissions", () => {
  test("parses names and maxSdkVersion", () => {
    expect(parsePermissions(PERMISSIONS_OK)).toEqual([
      { name: "android.permission.VIBRATE", maxSdkVersion: undefined },
      { name: "android.permission.SCHEDULE_EXACT_ALARM", maxSdkVersion: 32 },
      {
        name: "com.samueladekunle.whir.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION",
        maxSdkVersion: undefined,
      },
    ]);
  });

  test("accepts the allowlist", () => {
    expect(checkPermissions(parsePermissions(PERMISSIONS_OK))).toEqual([]);
  });

  test("rejects INTERNET and unknown permissions", () => {
    const declared = parsePermissions(
      "uses-permission: name='android.permission.INTERNET'\nuses-permission: name='android.permission.CAMERA'",
    );
    const problems = checkPermissions(declared);
    expect(problems).toContain("forbidden permission declared: android.permission.INTERNET");
    expect(problems).toContain("permission outside the allowlist: android.permission.CAMERA");
  });

  test("requires maxSdkVersion 32 on SCHEDULE_EXACT_ALARM", () => {
    const declared = parsePermissions(
      "uses-permission: name='android.permission.SCHEDULE_EXACT_ALARM'",
    );
    expect(checkPermissions(declared)).toEqual([
      "android.permission.SCHEDULE_EXACT_ALARM must declare maxSdkVersion=32, found none",
    ]);
  });
});

const XML_TREE = `N: android=http://schemas.android.com/apk/res/android (line=2)
  E: manifest (line=2)
    A: http://schemas.android.com/apk/res/android:versionCode(0x0101021b)=100
    E: application (line=10)
      E: activity (line=20)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="com.samueladekunle.whir.MainActivity" (Raw: "com.samueladekunle.whir.MainActivity")
        A: http://schemas.android.com/apk/res/android:exported(0x01010010)=true
        E: intent-filter (line=24)
          E: action (line=25)
      E: receiver (line=30)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="com.samueladekunle.whir.BootReceiver" (Raw: "com.samueladekunle.whir.BootReceiver")
        A: http://schemas.android.com/apk/res/android:exported(0x01010010)=false
      E: service (line=40)
        A: http://schemas.android.com/apk/res/android:name(0x01010003)="androidx.leaky.Service" (Raw: "androidx.leaky.Service")
        A: http://schemas.android.com/apk/res/android:exported(0x01010010)=true
`;

describe("manifest components", () => {
  test("parses components with exported flag", () => {
    expect(parseManifestComponents(XML_TREE)).toEqual([
      { kind: "activity", name: "com.samueladekunle.whir.MainActivity", exported: true },
      { kind: "receiver", name: "com.samueladekunle.whir.BootReceiver", exported: false },
      { kind: "service", name: "androidx.leaky.Service", exported: true },
    ]);
  });

  test("flags exported components outside the allowlist", () => {
    expect(checkExportedComponents(parseManifestComponents(XML_TREE))).toEqual([
      "exported service outside the allowlist: androidx.leaky.Service",
    ]);
  });

  test("requires the launcher activity to stay exported", () => {
    const hidden = XML_TREE.replace("exported(0x01010010)=true", "exported(0x01010010)=false");
    expect(checkExportedComponents(parseManifestComponents(hidden))).toContain(
      "allowlisted component must be exported: com.samueladekunle.whir.MainActivity",
    );
  });
});

describe("apk entries", () => {
  test("flags baseline profiles", () => {
    expect(checkApkEntries(["classes.dex", "assets/dexopt/baseline.prof"])).toEqual([
      "APK contains forbidden entry: assets/dexopt/baseline.prof",
    ]);
    expect(checkApkEntries(["classes.dex"])).toEqual([]);
  });
});

function buildApkWithSigningBlock(ids: readonly number[]): Uint8Array {
  const pairs = ids.map((id) => {
    const pair = new Uint8Array(8 + 4 + 4);
    const view = new DataView(pair.buffer);
    view.setBigUint64(0, 8n, true);
    view.setUint32(8, id, true);
    return pair;
  });
  const pairsLength = pairs.reduce((sum, pair) => sum + pair.length, 0);
  const blockSize = pairsLength + 8 + 16;
  const block = new Uint8Array(8 + pairsLength + 8 + 16);
  const blockView = new DataView(block.buffer);
  blockView.setBigUint64(0, BigInt(blockSize), true);
  let offset = 8;
  for (const pair of pairs) {
    block.set(pair, offset);
    offset += pair.length;
  }
  blockView.setBigUint64(offset, BigInt(blockSize), true);
  block.set(new TextEncoder().encode("APK Sig Block 42"), offset + 8);

  const localSection = new Uint8Array(64);
  const eocd = new Uint8Array(22);
  const eocdView = new DataView(eocd.buffer);
  eocdView.setUint32(0, 0x06054b50, true);
  eocdView.setUint32(16, localSection.length + block.length, true);
  const out = new Uint8Array(localSection.length + block.length + eocd.length);
  out.set(localSection, 0);
  out.set(block, localSection.length);
  out.set(eocd, localSection.length + block.length);
  return out;
}

describe("signing block", () => {
  test("lists pair ids", () => {
    expect(listSigningBlockIds(buildApkWithSigningBlock([0x7109871a, 0xf05368c0]))).toEqual([
      0x7109871a, 0xf05368c0,
    ]);
  });

  test("flags the dependency-info block", () => {
    expect(checkSigningBlock(buildApkWithSigningBlock([0x7109871a, 0x504b4453]))).toEqual([
      "APK signing block contains the Google dependency-info block",
    ]);
    expect(checkSigningBlock(buildApkWithSigningBlock([0x7109871a]))).toEqual([]);
  });

  test("requires both v2 and v3 signature blocks", () => {
    expect(checkSignatureSchemes(buildApkWithSigningBlock([0x7109871a, 0xf05368c0]))).toEqual([]);
    expect(checkSignatureSchemes(buildApkWithSigningBlock([0xf05368c0]))).toEqual([
      "APK is missing the v2 signature block",
    ]);
  });

  test("unsigned archives have no block", () => {
    const eocd = new Uint8Array(22);
    new DataView(eocd.buffer).setUint32(0, 0x06054b50, true);
    expect(listSigningBlockIds(eocd)).toEqual([]);
  });
});
