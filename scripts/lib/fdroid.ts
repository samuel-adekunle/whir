export interface FdroidConfigInput {
  repoUrl: string;
  keystorePath: string;
  keyAlias: string;
  passwordEnvVar: string;
  archiveOlder: number;
}

export function renderFdroidConfig(input: FdroidConfigInput): string {
  const lines = [
    `repo_url: ${input.repoUrl}`,
    "repo_name: Whir",
    "repo_description: Official F-Droid repository for Whir, an offline tactile focus timer and fidget dial.",
    "repo_icon: icon.png",
    `archive_older: ${input.archiveOlder}`,
    "make_current_version_link: false",
    "update_stats: false",
    `keystore: ${input.keystorePath}`,
    `repo_keyalias: ${input.keyAlias}`,
    `keystorepass: {env: ${input.passwordEnvVar}}`,
    `keypass: {env: ${input.passwordEnvVar}}`,
    "",
  ];
  return lines.join("\n");
}
