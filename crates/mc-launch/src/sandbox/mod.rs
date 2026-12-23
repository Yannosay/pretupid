use std::path::{Path, PathBuf};

use crate::error::LaunchResult;

#[cfg(windows)]
mod windows;

#[cfg(windows)]
pub use windows::{remove_container, SandboxedChild};

pub const HOME_FOLDER: &str = ".sandbox";
const AGENT: &[u8] = include_bytes!("../../assets/sandbox-agent.jar");
const AGENT_FILE: &str = "agent.jar";

#[derive(Debug, Clone)]
pub struct SandboxPolicy {
    pub id: String,
    pub game_dir: PathBuf,
    pub read_only: Vec<PathBuf>,
    pub allow_network: bool,
    pub allow_lan: bool,
}

pub const fn is_supported() -> bool {
    cfg!(windows)
}

pub fn container_name(id: &str) -> String {
    let id: String = id
        .chars()
        .filter(|c| c.is_ascii_alphanumeric())
        .take(40)
        .collect();
    format!("Pretupid.Instance.{id}")
}

impl SandboxPolicy {
    pub fn home(&self) -> PathBuf {
        self.game_dir.join(HOME_FOLDER)
    }

    pub fn temp(&self) -> PathBuf {
        self.home().join("temp")
    }

    pub fn container_name(&self) -> String {
        container_name(&self.id)
    }

    pub fn jvm_args(&self) -> Vec<String> {
        vec![
            format!("-Duser.home={}", self.home().display()),
            format!("-Djava.io.tmpdir={}", self.temp().display()),
            "-XX:-UsePerfData".to_string(),
            format!("-javaagent:{HOME_FOLDER}/{AGENT_FILE}"),
        ]
    }

    pub fn environment(&self) -> Vec<(String, String)> {
        const INHERITED: &[&str] = &[
            "SystemRoot",
            "SystemDrive",
            "windir",
            "ComSpec",
            "PATHEXT",
            "NUMBER_OF_PROCESSORS",
            "PROCESSOR_ARCHITECTURE",
            "PROCESSOR_IDENTIFIER",
            "OS",
            "ProgramData",
            "ProgramFiles",
            "ProgramFiles(x86)",
            "ProgramW6432",
            "CommonProgramFiles",
        ];
        let mut environment: Vec<(String, String)> = INHERITED
            .iter()
            .filter_map(|key| {
                std::env::var(key)
                    .ok()
                    .map(|value| (key.to_string(), value))
            })
            .collect();
        if let Ok(root) = std::env::var("SystemRoot") {
            environment.push(("PATH".to_string(), format!("{root}\\System32;{root}")));
        }
        let home = self.home().display().to_string();
        let temp = self.temp().display().to_string();
        environment.push(("USERNAME".to_string(), "Player".to_string()));
        environment.push(("USERPROFILE".to_string(), home.clone()));
        environment.push(("APPDATA".to_string(), format!("{home}\\AppData\\Roaming")));
        environment.push((
            "LOCALAPPDATA".to_string(),
            format!("{home}\\AppData\\Local"),
        ));
        environment.push(("TEMP".to_string(), temp.clone()));
        environment.push(("TMP".to_string(), temp));
        environment
    }

    pub fn prepare_home(&self) -> LaunchResult<()> {
        for dir in [
            self.temp(),
            self.home().join("AppData").join("Roaming"),
            self.home().join("AppData").join("Local"),
        ] {
            std::fs::create_dir_all(dir)?;
        }
        std::fs::write(self.home().join(AGENT_FILE), AGENT)?;
        Ok(())
    }
}

pub fn java_is_shareable(java: &Path, managed_dir: &Path) -> bool {
    if java.starts_with(managed_dir) {
        return true;
    }
    ["ProgramFiles", "ProgramW6432", "ProgramFiles(x86)"]
        .iter()
        .filter_map(std::env::var_os)
        .any(|root| java.starts_with(PathBuf::from(root)))
}

pub fn quote_windows_arg(arg: &str) -> String {
    if !arg.is_empty() && !arg.contains([' ', '\t', '\n', '\u{b}', '"']) {
        return arg.to_string();
    }
    let mut out = String::with_capacity(arg.len() + 2);
    out.push('"');
    let mut backslashes = 0usize;
    for c in arg.chars() {
        match c {
            '\\' => backslashes += 1,
            '"' => {
                out.extend(std::iter::repeat('\\').take(backslashes * 2 + 1));
                out.push('"');
                backslashes = 0;
            }
            _ => {
                out.extend(std::iter::repeat('\\').take(backslashes));
                out.push(c);
                backslashes = 0;
            }
        }
    }
    out.extend(std::iter::repeat('\\').take(backslashes * 2));
    out.push('"');
    out
}

#[cfg(test)]
mod tests {
    use super::*;

    fn policy() -> SandboxPolicy {
        SandboxPolicy {
            id: "0b5f4c2e-1d9a-4f53-9a51-3d1c2b7e8f01".to_string(),
            game_dir: PathBuf::from("game"),
            read_only: Vec::new(),
            allow_network: true,
            allow_lan: false,
        }
    }

    #[test]
    fn container_names_fit_the_windows_limit() {
        let name = policy().container_name();
        assert!(name.len() <= 64);
        assert!(name.starts_with("Pretupid.Instance.0b5f4c2e1d9a"));
    }

    #[test]
    fn environment_hides_the_real_profile() {
        std::env::set_var("PRETUPID_TEST_SECRET", "secret");
        let environment = policy().environment();
        assert!(environment.iter().all(|(k, _)| k != "PRETUPID_TEST_SECRET"));
        let appdata = environment.iter().find(|(k, _)| k == "APPDATA").unwrap();
        assert!(appdata.1.contains(HOME_FOLDER));
    }

    #[test]
    fn quoting_follows_the_windows_rules() {
        assert_eq!(quote_windows_arg("plain"), "plain");
        assert_eq!(quote_windows_arg(""), "\"\"");
        assert_eq!(quote_windows_arg("a b"), "\"a b\"");
        assert_eq!(quote_windows_arg("a \"b\""), "\"a \\\"b\\\"\"");
        assert_eq!(quote_windows_arg("C:\\a b\\"), "\"C:\\a b\\\\\"");
    }
}
