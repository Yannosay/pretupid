use std::path::PathBuf;
use std::time::Duration;

use mc_launch::{
    LaunchAccount, LaunchEvent, LaunchRequest, LaunchSettings, Launcher, LoaderKind,
    SandboxOptions, VersionResolver,
};
use tokio::sync::{mpsc, watch};

#[tokio::main]
async fn main() {
    let mut args = std::env::args().skip(1);
    let usage =
        "launch_offline <data-dir> <version> <loader[@version]> <sandbox|direct> <seconds> [game args]";
    let base = PathBuf::from(args.next().expect(usage));
    let version = args.next().expect(usage);
    let loader = args.next().expect(usage);
    let (loader, loader_version) = match loader.split_once('@') {
        Some((loader, version)) => (loader.to_string(), Some(version.to_string())),
        None => (loader, None),
    };
    let loader = LoaderKind::parse(&loader).expect(usage);
    let sandboxed = args.next().expect(usage) == "sandbox";
    let seconds: u64 = args.next().expect(usage).parse().expect(usage);

    let meta = base.join("meta");
    std::fs::create_dir_all(&meta).unwrap();
    let launcher = Launcher::new(
        base.join("profiles"),
        base.join("caches"),
        VersionResolver::new(meta),
    );
    let request = LaunchRequest {
        profile_name: "offline".to_string(),
        version_id: version,
        loader,
        loader_version,
        settings: LaunchSettings {
            memory_min_mb: 512,
            memory_max_mb: 3072,
            resolution_width: 960,
            resolution_height: 540,
            fullscreen: false,
            java_path: None,
            auto_install_java: true,
            extra_jvm_args: Vec::new(),
            extra_game_args: args.collect(),
            verify_files: false,
            quick_play_server: None,
            sandbox: sandboxed.then(|| SandboxOptions {
                id: "launch-offline-example".to_string(),
                allow_network: true,
                allow_lan: false,
            }),
        },
        account: LaunchAccount {
            username: "Player".to_string(),
            uuid: "00000000000000000000000000000000".to_string(),
            access_token: "0".to_string(),
        },
    };

    let (event_tx, mut event_rx) = mpsc::unbounded_channel();
    let (cancel_tx, cancel_rx) = watch::channel(false);
    let run = tokio::spawn(async move { launcher.launch(request, event_tx, cancel_rx).await });
    while let Some(event) = event_rx.recv().await {
        match event {
            LaunchEvent::Log { line } => println!("{line}"),
            LaunchEvent::Started { pid } => {
                println!("started {pid}");
                let cancel = cancel_tx.clone();
                tokio::spawn(async move {
                    tokio::time::sleep(Duration::from_secs(seconds)).await;
                    cancel.send(true).ok();
                });
            }
            LaunchEvent::Failed { message } => println!("failed: {message}"),
            LaunchEvent::Exited { code } => {
                println!("exited {code:?}");
                break;
            }
            LaunchEvent::Progress { .. } => {}
        }
    }
    run.await.unwrap().ok();
}
