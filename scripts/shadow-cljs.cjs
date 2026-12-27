const path = require("node:path");
const { spawnSync } = require("node:child_process");

const repoRoot = path.resolve(__dirname, "..");
const javaBin = process.env.JAVA_HOME
  ? path.join(process.env.JAVA_HOME, "bin", "java")
  : "java";

function javaMajorVersion() {
  const probe = spawnSync(javaBin, ["-version"], { encoding: "utf8" });
  const output = `${probe.stdout || ""}\n${probe.stderr || ""}`;
  const match = output.match(/version\s+"(?:1\.)?(\d+)/);
  return match ? Number.parseInt(match[1], 10) : null;
}

function withJavaCompatibilityOptions(env) {
  const major = javaMajorVersion();
  const selectedEnv = process.env.JAVA_HOME
    ? {
        ...env,
        PATH: `${path.join(process.env.JAVA_HOME, "bin")}${path.delimiter}${env.PATH || ""}`,
      }
    : env;
  const current = (selectedEnv.JAVA_TOOL_OPTIONS || "").trim();
  const options = current ? current.split(/\s+/) : [];

  if (major !== null && major >= 17 && !options.includes("--enable-native-access=ALL-UNNAMED")) {
    options.push("--enable-native-access=ALL-UNNAMED");
  }
  if (
    major !== null &&
    major >= 24 &&
    !options.some((option) => option.startsWith("--sun-misc-unsafe-memory-access="))
  ) {
    // shadow-cljs 2.28.x currently brings protobuf-java 3.21.x through the
    // Closure compiler. New JDKs warn before that transitive dependency is
    // replaced upstream; allow the still-supported access deliberately.
    options.push("--sun-misc-unsafe-memory-access=allow");
  }

  return options.length > 0
    ? { ...selectedEnv, JAVA_TOOL_OPTIONS: options.join(" ") }
    : selectedEnv;
}

const shadowBin = path.join(repoRoot, "node_modules", ".bin", "shadow-cljs");
const result = spawnSync(shadowBin, process.argv.slice(2), {
  cwd: repoRoot,
  env: withJavaCompatibilityOptions(process.env),
  stdio: "inherit",
});

if (result.error) throw result.error;
process.exit(result.status ?? 1);
