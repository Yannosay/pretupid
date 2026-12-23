use std::ffi::{c_void, OsStr};
use std::os::windows::ffi::OsStrExt;
use std::os::windows::io::FromRawHandle;
use std::path::Path;
use std::ptr::{null, null_mut};

use windows_sys::Win32::Foundation::{
    CloseHandle, LocalFree, SetHandleInformation, ERROR_SUCCESS, HANDLE, HANDLE_FLAG_INHERIT,
    WAIT_OBJECT_0,
};
use windows_sys::Win32::Security::Authorization::{
    ConvertSidToStringSidW, ConvertStringSidToSidW, GetNamedSecurityInfoW, SetEntriesInAclW,
    SetNamedSecurityInfoW, EXPLICIT_ACCESS_W, GRANT_ACCESS, SE_FILE_OBJECT, TRUSTEE_IS_SID,
    TRUSTEE_IS_UNKNOWN, TRUSTEE_W,
};
use windows_sys::Win32::Security::Isolation::{
    CreateAppContainerProfile, DeleteAppContainerProfile, DeriveAppContainerSidFromAppContainerName,
};
use windows_sys::Win32::Security::{
    EqualSid, FreeSid, GetAce, ACCESS_ALLOWED_ACE, ACE_HEADER, ACL, CONTAINER_INHERIT_ACE,
    DACL_SECURITY_INFORMATION, OBJECT_INHERIT_ACE, PSECURITY_DESCRIPTOR, PSID, SECURITY_ATTRIBUTES,
    SECURITY_CAPABILITIES, SID_AND_ATTRIBUTES, SUB_CONTAINERS_AND_OBJECTS_INHERIT,
};
use windows_sys::Win32::Storage::FileSystem::{
    DELETE, FILE_GENERIC_EXECUTE, FILE_GENERIC_READ, FILE_GENERIC_WRITE,
};
use windows_sys::Win32::System::Pipes::CreatePipe;
use windows_sys::Win32::System::Threading::{
    CreateProcessW, DeleteProcThreadAttributeList, GetExitCodeProcess,
    InitializeProcThreadAttributeList, TerminateProcess, UpdateProcThreadAttribute,
    WaitForSingleObject, CREATE_UNICODE_ENVIRONMENT, DETACHED_PROCESS,
    EXTENDED_STARTUPINFO_PRESENT, INFINITE, LPPROC_THREAD_ATTRIBUTE_LIST, PROCESS_INFORMATION,
    PROC_THREAD_ATTRIBUTE_CHILD_PROCESS_POLICY, PROC_THREAD_ATTRIBUTE_HANDLE_LIST,
    PROC_THREAD_ATTRIBUTE_SECURITY_CAPABILITIES, STARTF_USESTDHANDLES, STARTUPINFOEXW,
};

use super::{quote_windows_arg, SandboxPolicy};
use crate::error::{LaunchError, LaunchResult};

const ACCESS_ALLOWED_ACE_TYPE: u8 = 0;
const SE_GROUP_ENABLED: u32 = 4;
const CHILD_PROCESS_RESTRICTED: u32 = 1;
const CAPABILITY_SHARED_FILES: &str =
    "S-1-15-3-1024-3524263908-2451997964-793467479-3340415368-1399980927-430352666-4060900806-4168323612";
const CAPABILITY_INTERNET_CLIENT: &str = "S-1-15-3-1";
const CAPABILITY_PRIVATE_NETWORK: &str = "S-1-15-3-3";
const HRESULT_ALREADY_EXISTS: i32 = 0x8007_00B7_u32 as i32;

const READ_RIGHTS: u32 = FILE_GENERIC_READ | FILE_GENERIC_EXECUTE;
const WRITE_RIGHTS: u32 = READ_RIGHTS | FILE_GENERIC_WRITE | DELETE;

fn wide(value: impl AsRef<OsStr>) -> Vec<u16> {
    value.as_ref().encode_wide().chain(Some(0)).collect()
}

fn failure(action: &str) -> LaunchError {
    LaunchError::LaunchFailed(format!(
        "sandbox could not {action}: {}",
        std::io::Error::last_os_error()
    ))
}

fn failure_code(action: &str, code: u32) -> LaunchError {
    LaunchError::LaunchFailed(format!(
        "sandbox could not {action}: {}",
        std::io::Error::from_raw_os_error(code as i32)
    ))
}

struct ContainerSid(PSID);

impl ContainerSid {
    fn open(name: &str) -> LaunchResult<Self> {
        let wide_name = wide(name);
        let display = wide("Pretupid sandboxed instance");
        let mut sid: PSID = null_mut();
        let created = unsafe {
            CreateAppContainerProfile(
                wide_name.as_ptr(),
                display.as_ptr(),
                display.as_ptr(),
                null(),
                0,
                &mut sid,
            )
        };
        if created >= 0 {
            return Ok(Self(sid));
        }
        if created != HRESULT_ALREADY_EXISTS {
            return Err(LaunchError::LaunchFailed(format!(
                "sandbox could not be created (0x{created:08X})"
            )));
        }
        let derived =
            unsafe { DeriveAppContainerSidFromAppContainerName(wide_name.as_ptr(), &mut sid) };
        if derived < 0 {
            return Err(LaunchError::LaunchFailed(format!(
                "sandbox could not be opened (0x{derived:08X})"
            )));
        }
        Ok(Self(sid))
    }

    fn text(&self) -> LaunchResult<String> {
        let mut raw: *mut u16 = null_mut();
        if unsafe { ConvertSidToStringSidW(self.0, &mut raw) } == 0 {
            return Err(failure("read its identity"));
        }
        let mut length = 0usize;
        let text = unsafe {
            while *raw.add(length) != 0 {
                length += 1;
            }
            String::from_utf16_lossy(std::slice::from_raw_parts(raw, length))
        };
        unsafe { LocalFree(raw.cast()) };
        Ok(text)
    }
}

impl Drop for ContainerSid {
    fn drop(&mut self) {
        unsafe { FreeSid(self.0) };
    }
}

struct LocalSid(PSID);

impl LocalSid {
    fn parse(text: &str) -> LaunchResult<Self> {
        let wide_text = wide(text);
        let mut sid: PSID = null_mut();
        if unsafe { ConvertStringSidToSidW(wide_text.as_ptr(), &mut sid) } == 0 {
            return Err(failure("resolve a security identifier"));
        }
        Ok(Self(sid))
    }
}

impl Drop for LocalSid {
    fn drop(&mut self) {
        unsafe { LocalFree(self.0) };
    }
}

unsafe fn already_granted(acl: *const ACL, sid: PSID, rights: u32) -> bool {
    if acl.is_null() {
        return false;
    }
    let inherit = (OBJECT_INHERIT_ACE | CONTAINER_INHERIT_ACE) as u8;
    for index in 0..u32::from((*acl).AceCount) {
        let mut raw: *mut c_void = null_mut();
        if GetAce(acl, index, &mut raw) == 0 {
            continue;
        }
        let header = raw.cast::<ACE_HEADER>();
        if (*header).AceType != ACCESS_ALLOWED_ACE_TYPE || (*header).AceFlags & inherit != inherit {
            continue;
        }
        let ace = raw.cast::<ACCESS_ALLOWED_ACE>();
        let ace_sid = std::ptr::addr_of!((*ace).SidStart) as PSID;
        if EqualSid(ace_sid, sid) != 0 && (*ace).Mask & rights == rights {
            return true;
        }
    }
    false
}

fn grant(path: &Path, sid: PSID, rights: u32) -> LaunchResult<()> {
    let wide_path = wide(path);
    let mut acl: *mut ACL = null_mut();
    let mut descriptor: PSECURITY_DESCRIPTOR = null_mut();
    let read = unsafe {
        GetNamedSecurityInfoW(
            wide_path.as_ptr(),
            SE_FILE_OBJECT,
            DACL_SECURITY_INFORMATION,
            null_mut(),
            null_mut(),
            &mut acl,
            null_mut(),
            &mut descriptor,
        )
    };
    if read != ERROR_SUCCESS {
        return Err(failure_code(
            &format!("read permissions of {}", path.display()),
            read,
        ));
    }
    if unsafe { already_granted(acl, sid, rights) } {
        unsafe { LocalFree(descriptor) };
        return Ok(());
    }

    let access = EXPLICIT_ACCESS_W {
        grfAccessPermissions: rights,
        grfAccessMode: GRANT_ACCESS,
        grfInheritance: SUB_CONTAINERS_AND_OBJECTS_INHERIT,
        Trustee: TRUSTEE_W {
            pMultipleTrustee: null_mut(),
            MultipleTrusteeOperation: 0,
            TrusteeForm: TRUSTEE_IS_SID,
            TrusteeType: TRUSTEE_IS_UNKNOWN,
            ptstrName: sid.cast(),
        },
    };
    let mut updated: *mut ACL = null_mut();
    let built = unsafe { SetEntriesInAclW(1, &access, acl, &mut updated) };
    if built != ERROR_SUCCESS {
        unsafe { LocalFree(descriptor) };
        return Err(failure_code("prepare permissions", built));
    }
    let written = unsafe {
        SetNamedSecurityInfoW(
            wide_path.as_ptr(),
            SE_FILE_OBJECT,
            DACL_SECURITY_INFORMATION,
            null_mut(),
            null_mut(),
            updated,
            null(),
        )
    };
    unsafe {
        LocalFree(updated.cast());
        LocalFree(descriptor);
    }
    if written != ERROR_SUCCESS {
        return Err(failure_code(
            &format!("set permissions of {}", path.display()),
            written,
        ));
    }
    Ok(())
}

struct OwnedHandle(HANDLE);

impl Drop for OwnedHandle {
    fn drop(&mut self) {
        if !self.0.is_null() {
            unsafe { CloseHandle(self.0) };
        }
    }
}

fn output_pipe() -> LaunchResult<(std::fs::File, OwnedHandle)> {
    let attributes = SECURITY_ATTRIBUTES {
        nLength: std::mem::size_of::<SECURITY_ATTRIBUTES>() as u32,
        lpSecurityDescriptor: null_mut(),
        bInheritHandle: 1,
    };
    let mut read: HANDLE = null_mut();
    let mut write: HANDLE = null_mut();
    if unsafe { CreatePipe(&mut read, &mut write, &attributes, 0) } == 0 {
        return Err(failure("open an output pipe"));
    }
    let reader = unsafe { std::fs::File::from_raw_handle(read.cast()) };
    let writer = OwnedHandle(write);
    if unsafe { SetHandleInformation(read, HANDLE_FLAG_INHERIT, 0) } == 0 {
        return Err(failure("protect an output pipe"));
    }
    Ok((reader, writer))
}

struct AttributeList {
    buffer: Vec<usize>,
}

impl AttributeList {
    fn new(count: u32) -> LaunchResult<Self> {
        let mut size = 0usize;
        unsafe { InitializeProcThreadAttributeList(null_mut(), count, 0, &mut size) };
        let mut list = Self {
            buffer: vec![0usize; size.div_ceil(std::mem::size_of::<usize>())],
        };
        if unsafe { InitializeProcThreadAttributeList(list.pointer(), count, 0, &mut size) } == 0 {
            return Err(failure("prepare the process"));
        }
        Ok(list)
    }

    fn pointer(&mut self) -> LPPROC_THREAD_ATTRIBUTE_LIST {
        self.buffer.as_mut_ptr().cast()
    }

    fn set(&mut self, attribute: u32, value: *const c_void, size: usize) -> LaunchResult<()> {
        let updated = unsafe {
            UpdateProcThreadAttribute(
                self.pointer(),
                0,
                attribute as usize,
                value,
                size,
                null_mut(),
                null(),
            )
        };
        if updated == 0 {
            return Err(failure("apply its restrictions"));
        }
        Ok(())
    }
}

impl Drop for AttributeList {
    fn drop(&mut self) {
        unsafe { DeleteProcThreadAttributeList(self.pointer()) };
    }
}

fn environment_block(variables: &[(String, String)]) -> Vec<u16> {
    let mut sorted: Vec<&(String, String)> = variables.iter().collect();
    sorted.sort_by_key(|(key, _)| key.to_uppercase());
    let mut block = Vec::new();
    for (key, value) in sorted {
        block.extend(OsStr::new(&format!("{key}={value}")).encode_wide());
        block.push(0);
    }
    block.push(0);
    block
}

pub struct SandboxedChild {
    process: usize,
    pub pid: u32,
    pub stdout: Option<std::fs::File>,
    pub stderr: Option<std::fs::File>,
}

impl SandboxedChild {
    pub fn spawn(policy: &SandboxPolicy, program: &Path, args: &[String]) -> LaunchResult<Self> {
        policy.prepare_home()?;
        let container = ContainerSid::open(&policy.container_name())?;
        tracing::info!("sandbox identity {}", container.text()?);
        grant(&policy.game_dir, container.0, WRITE_RIGHTS)?;
        let shared_files = LocalSid::parse(CAPABILITY_SHARED_FILES)?;
        for path in policy.read_only.iter().filter(|p| p.exists()) {
            grant(path, shared_files.0, READ_RIGHTS)?;
        }
        let mut capability_sids = vec![shared_files];
        if policy.allow_network {
            capability_sids.push(LocalSid::parse(CAPABILITY_INTERNET_CLIENT)?);
        }
        if policy.allow_lan {
            capability_sids.push(LocalSid::parse(CAPABILITY_PRIVATE_NETWORK)?);
        }
        let mut capabilities: Vec<SID_AND_ATTRIBUTES> = capability_sids
            .iter()
            .map(|sid| SID_AND_ATTRIBUTES {
                Sid: sid.0,
                Attributes: SE_GROUP_ENABLED,
            })
            .collect();
        let security = SECURITY_CAPABILITIES {
            AppContainerSid: container.0,
            Capabilities: capabilities.as_mut_ptr(),
            CapabilityCount: capabilities.len() as u32,
            Reserved: 0,
        };

        let (stdout, stdout_writer) = output_pipe()?;
        let (stderr, stderr_writer) = output_pipe()?;
        let inherited = [stdout_writer.0, stderr_writer.0];
        let child_policy = CHILD_PROCESS_RESTRICTED;

        let mut attributes = AttributeList::new(3)?;
        attributes.set(
            PROC_THREAD_ATTRIBUTE_SECURITY_CAPABILITIES,
            std::ptr::addr_of!(security).cast(),
            std::mem::size_of::<SECURITY_CAPABILITIES>(),
        )?;
        attributes.set(
            PROC_THREAD_ATTRIBUTE_HANDLE_LIST,
            inherited.as_ptr().cast(),
            std::mem::size_of_val(&inherited),
        )?;
        attributes.set(
            PROC_THREAD_ATTRIBUTE_CHILD_PROCESS_POLICY,
            std::ptr::addr_of!(child_policy).cast(),
            std::mem::size_of::<u32>(),
        )?;

        let mut startup: STARTUPINFOEXW = unsafe { std::mem::zeroed() };
        startup.StartupInfo.cb = std::mem::size_of::<STARTUPINFOEXW>() as u32;
        startup.StartupInfo.dwFlags = STARTF_USESTDHANDLES;
        startup.StartupInfo.hStdOutput = stdout_writer.0;
        startup.StartupInfo.hStdError = stderr_writer.0;
        startup.lpAttributeList = attributes.pointer();

        let mut command_line = quote_windows_arg(&program.display().to_string());
        for arg in args {
            command_line.push(' ');
            command_line.push_str(&quote_windows_arg(arg));
        }
        let application = wide(program);
        let mut command_line = wide(&command_line);
        let directory = wide(&policy.game_dir);
        let environment = environment_block(&policy.environment());
        let mut info: PROCESS_INFORMATION = unsafe { std::mem::zeroed() };
        let created = unsafe {
            CreateProcessW(
                application.as_ptr(),
                command_line.as_mut_ptr(),
                null(),
                null(),
                1,
                EXTENDED_STARTUPINFO_PRESENT | CREATE_UNICODE_ENVIRONMENT | DETACHED_PROCESS,
                environment.as_ptr().cast(),
                directory.as_ptr(),
                std::ptr::addr_of!(startup.StartupInfo),
                &mut info,
            )
        };
        if created == 0 {
            return Err(failure(&format!("start {}", program.display())));
        }
        unsafe { CloseHandle(info.hThread) };
        Ok(Self {
            process: info.hProcess as usize,
            pid: info.dwProcessId,
            stdout: Some(stdout),
            stderr: Some(stderr),
        })
    }

    fn handle(&self) -> HANDLE {
        self.process as HANDLE
    }

    pub fn kill(&self) {
        unsafe { TerminateProcess(self.handle(), 1) };
    }

    pub async fn wait(&self) -> LaunchResult<i32> {
        let process = self.process;
        tokio::task::spawn_blocking(move || {
            let handle = process as HANDLE;
            if unsafe { WaitForSingleObject(handle, INFINITE) } != WAIT_OBJECT_0 {
                return Err(failure("wait for the game"));
            }
            let mut code = 0u32;
            if unsafe { GetExitCodeProcess(handle, &mut code) } == 0 {
                return Err(failure("read the exit code"));
            }
            Ok(code as i32)
        })
        .await
        .map_err(|e| LaunchError::LaunchFailed(e.to_string()))?
    }
}

impl Drop for SandboxedChild {
    fn drop(&mut self) {
        unsafe { CloseHandle(self.handle()) };
    }
}

pub fn remove_container(name: &str) {
    let wide_name = wide(name);
    unsafe { DeleteAppContainerProfile(wide_name.as_ptr()) };
}
