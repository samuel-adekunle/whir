import { describe, expect, test } from "bun:test";
import { findDeniedDependencies } from "./check_deps.ts";

describe("dependency denylist", () => {
  test("passes a clean tree", () => {
    const tree = `releaseRuntimeClasspath
+--- androidx.compose.material3:material3:1.5.0
\\--- org.jetbrains.kotlin:kotlin-stdlib:2.5.0`;
    expect(findDeniedDependencies(tree)).toEqual([]);
  });

  test("flags Play Services, Firebase, and Play Core", () => {
    const tree = `+--- com.google.android.gms:play-services-base:18.5.0
+--- com.google.firebase:firebase-common:21.0.0
\\--- com.google.android.play:core:1.10.3
+--- com.google.android.material:material:1.12.0`;
    expect(findDeniedDependencies(tree)).toEqual([
      "+--- com.google.android.gms:play-services-base:18.5.0",
      "+--- com.google.firebase:firebase-common:21.0.0",
      "\\--- com.google.android.play:core:1.10.3",
    ]);
  });
});
