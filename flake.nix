{
  description = "Whir: tactile focus dial for Android (dev shell)";

  inputs.nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";

  outputs =
    { self, nixpkgs }:
    let
      system = "x86_64-linux";
      pkgs = import nixpkgs {
        inherit system;
        config = {
          allowUnfree = true;
          android_sdk.accept_license = true;
        };
      };
      androidComposition = pkgs.androidenv.composeAndroidPackages {
        platformVersions = [ "37.1" ];
        buildToolsVersions = [ "37.0.0" ];
        platformToolsVersion = "37.0.3";
        includeEmulator = false;
        includeSystemImages = false;
        includeNDK = false;
      };
      androidSdk = androidComposition.androidsdk;
      sdkRoot = "${androidSdk}/libexec/android-sdk";
    in
    {
      devShells.${system}.default = pkgs.mkShell {
        packages = [
          pkgs.jdk21
          androidSdk
          pkgs.fdroidserver
          pkgs.apksigcopier
          pkgs.diffoscope
          pkgs.bun
          pkgs.git
          pkgs.jujutsu
          pkgs.imagemagick
          pkgs.librsvg
          pkgs.qrencode
        ];
        JAVA_HOME = "${pkgs.jdk21.home}";
        ANDROID_HOME = sdkRoot;
        ANDROID_SDK_ROOT = sdkRoot;
        shellHook = ''
          echo "whir devShell: JDK $(java -version 2>&1 | head -1 | cut -d'"' -f2), Android SDK at $ANDROID_HOME"
        '';
      };
    };
}
