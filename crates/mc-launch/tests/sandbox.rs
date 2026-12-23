#![cfg(windows)]

use std::io::Read;
use std::path::{Path, PathBuf};

use mc_launch::sandbox::{self, SandboxPolicy, SandboxedChild};

struct Lab {
    root: tempfile::TempDir,
    policy: SandboxPolicy,
}

impl Drop for Lab {
    fn drop(&mut self) {
        sandbox::remove_container(&self.policy.container_name());
    }
}

fn lab() -> Lab {
    let root = tempfile::tempdir().unwrap();
    let game_dir = root.path().join("game");
    let shared = root.path().join("shared");
    std::fs::create_dir_all(&game_dir).unwrap();
    std::fs::create_dir_all(&shared).unwrap();
    std::fs::write(root.path().join("secret.txt"), "browser-cookies").unwrap();
    std::fs::write(shared.join("library.txt"), "shared-library").unwrap();
    let policy = SandboxPolicy {
        id: uuid::Uuid::new_v4().to_string(),
        game_dir,
        read_only: vec![shared],
        allow_network: false,
        allow_lan: false,
    };
    Lab { root, policy }
}

async fn run(lab: &Lab, script: &str) -> (i32, String) {
    let batch = lab.policy.game_dir.join("run.cmd");
    std::fs::write(&batch, format!("@echo off\r\n{script}\r\n")).unwrap();
    let shell = PathBuf::from(std::env::var("SystemRoot").unwrap())
        .join("System32")
        .join("cmd.exe");
    let args = ["/d", "/c", "run.cmd"].map(String::from);
    let mut child = SandboxedChild::spawn(&lab.policy, &shell, &args).unwrap();
    let mut stdout = child.stdout.take().unwrap();
    let mut stderr = child.stderr.take().unwrap();
    let errors = std::thread::spawn(move || {
        let mut text = Vec::new();
        stderr.read_to_end(&mut text).ok();
        text
    });
    let mut text = Vec::new();
    stdout.read_to_end(&mut text).unwrap();
    text.extend(errors.join().unwrap());
    let code = child.wait().await.unwrap();
    (code, String::from_utf8_lossy(&text).to_string())
}

fn quoted(path: &Path) -> String {
    format!("\"{}\"", path.display())
}

#[tokio::test]
async fn files_outside_the_instance_cannot_be_read() {
    let lab = lab();
    let secret = lab.root.path().join("secret.txt");
    assert!(secret.exists());
    let (code, output) = run(&lab, &format!("type {}", quoted(&secret))).await;
    assert_ne!(code, 0, "{output}");
    assert!(!output.contains("browser-cookies"), "{output}");
}

#[tokio::test]
async fn files_outside_the_instance_cannot_be_written() {
    let lab = lab();
    let target = lab.root.path().join("planted.txt");
    run(&lab, &format!("echo planted> {}", quoted(&target))).await;
    assert!(!target.exists());
    let shared = lab.root.path().join("shared").join("library.txt");
    run(&lab, &format!("echo planted> {}", quoted(&shared))).await;
    assert_eq!(std::fs::read_to_string(shared).unwrap(), "shared-library");
}

#[tokio::test]
async fn the_instance_and_shared_files_stay_usable() {
    let lab = lab();
    let shared = lab.root.path().join("shared").join("library.txt");
    let (code, output) = run(
        &lab,
        &format!(
            "echo saved> world.txt\r\ntype world.txt\r\ntype {}",
            quoted(&shared)
        ),
    )
    .await;
    assert!(output.contains("saved"), "{code}: {output}");
    assert!(output.contains("shared-library"), "{output}");
    assert!(lab.policy.game_dir.join("world.txt").exists());
}

#[tokio::test]
async fn folders_outside_the_instance_cannot_be_listed() {
    let lab = lab();
    let (_, output) = run(&lab, &format!("dir /b {}", quoted(lab.root.path()))).await;
    assert!(!output.contains("secret.txt"), "{output}");
}

#[tokio::test]
async fn links_to_outside_folders_cannot_be_planted() {
    let lab = lab();
    let outside = lab.root.path().join("documents");
    std::fs::create_dir_all(&outside).unwrap();
    std::fs::write(outside.join("letter.txt"), "letter").unwrap();
    run(
        &lab,
        &format!(
            "mklink /J saves {0}\r\nmklink /D worlds {0}",
            quoted(&outside)
        ),
    )
    .await;
    for link in ["saves", "worlds"] {
        assert!(!lab.policy.game_dir.join(link).join("letter.txt").exists());
    }
}

#[tokio::test]
async fn other_programs_cannot_be_started() {
    let lab = lab();
    let (_, output) = run(
        &lab,
        "%SystemRoot%\\System32\\whoami.exe > started.txt\r\necho done",
    )
    .await;
    assert!(output.contains("done"), "{output}");
    let started = std::fs::read_to_string(lab.policy.game_dir.join("started.txt"));
    assert!(started.unwrap_or_default().trim().is_empty());
}

#[tokio::test]
async fn the_real_profile_is_hidden() {
    let lab = lab();
    let (_, output) = run(
        &lab,
        "echo %APPDATA%\r\ndir \"%SystemDrive%\\Users\\%USERNAME%\"",
    )
    .await;
    assert!(output.contains(sandbox::HOME_FOLDER), "{output}");
}

#[tokio::test]
async fn a_running_game_can_be_stopped() {
    let lab = lab();
    std::fs::write(
        lab.policy.game_dir.join("loop.cmd"),
        "@echo off\r\n:again\r\ngoto again\r\n",
    )
    .unwrap();
    let shell = PathBuf::from(std::env::var("SystemRoot").unwrap())
        .join("System32")
        .join("cmd.exe");
    let args = ["/d", "/c", "loop.cmd"].map(String::from);
    let child = SandboxedChild::spawn(&lab.policy, &shell, &args).unwrap();
    child.kill();
    assert_eq!(child.wait().await.unwrap(), 1);
}
