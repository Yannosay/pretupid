package sun.nio.fs;

import java.io.IOException;
import java.nio.file.AccessDeniedException;

final class SandboxRealPath {
    private SandboxRealPath() {
    }

    static String getRealPath(WindowsPath input, boolean resolveLinks) throws IOException {
        try {
            return WindowsLinkSupport.getRealPath(input, resolveLinks);
        } catch (AccessDeniedException unlistableParent) {
            String path = WindowsLinkSupport.getFinalPath(input);
            if (path == null) {
                throw unlistableParent;
            }
            return path;
        }
    }
}
