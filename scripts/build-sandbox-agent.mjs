import { execFileSync } from "node:child_process";
import { mkdirSync, mkdtempSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const root = resolve(dirname(fileURLToPath(import.meta.url)), "..", "crates", "mc-launch");
const agent = join(root, "sandbox-agent");
const output = join(root, "assets", "sandbox-agent.jar");
const classes = mkdtempSync(join(tmpdir(), "sandbox-agent-"));
const bin = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, "bin") : "";
const run = (tool, args) => execFileSync(join(bin, tool), args, { stdio: "inherit" });

try {
  mkdirSync(dirname(output), { recursive: true });
  run("javac", [
    "--release", "8", "-Xlint:-options", "-g:none", "-implicit:none",
    "-sourcepath", join(agent, "stubs"),
    "-d", classes,
    join(agent, "src/pretupid/sandbox/SandboxAgent.java"),
    join(agent, "src/pretupid/sandbox/ClassPatch.java"),
    join(agent, "src/sun/nio/fs/SandboxRealPath.java"),
  ]);
  run("jar", [
    "--create", "--file", output, "--manifest", join(agent, "manifest.txt"),
    "--date", "2020-01-01T00:00:00Z", "-C", classes, ".",
  ]);
} finally {
  rmSync(classes, { recursive: true, force: true });
}
