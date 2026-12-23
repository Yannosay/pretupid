package sun.nio.fs;

import java.io.IOException;

class WindowsLinkSupport {
    static native String getRealPath(WindowsPath input, boolean resolveLinks) throws IOException;

    static native String getFinalPath(WindowsPath input) throws IOException;
}
