package pretupid.sandbox;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.ProtectionDomain;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

public final class SandboxAgent {
    private static final String PATHS = "sun/nio/fs/WindowsPath";
    private static final String LINKS = "sun/nio/fs/WindowsLinkSupport";
    private static final String REAL_PATH = "sun/nio/fs/SandboxRealPath";
    private static final String FILES = "java/io/WinNTFileSystem";
    private static final short LONGEST_FILE_NAME = 255;

    private SandboxAgent() {
    }

    public static void premain(String arguments, Instrumentation instrumentation) throws Exception {
        Class<?> paths = Class.forName(PATHS.replace('/', '.'));
        define(paths, instrumentation);
        ClassFileTransformer transformer = new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String name, Class<?> type, ProtectionDomain domain,
                    byte[] bytes) {
                try {
                    if (PATHS.equals(name)) {
                        return new ClassPatch(bytes).redirect(LINKS, "getRealPath", REAL_PATH);
                    }
                    if (FILES.equals(name)) {
                        return new ClassPatch(bytes).answer("getNameMax", "(Ljava/lang/String;)I", LONGEST_FILE_NAME);
                    }
                    return null;
                } catch (IOException damaged) {
                    throw new IllegalStateException(damaged);
                }
            }
        };
        instrumentation.addTransformer(transformer, true);
        try {
            instrumentation.retransformClasses(paths, Class.forName(FILES.replace('/', '.')));
        } finally {
            instrumentation.removeTransformer(transformer);
        }
    }

    private static void define(Class<?> target, Instrumentation instrumentation) throws Exception {
        byte[] bytes = read("/" + REAL_PATH + ".class");
        Method getModule;
        try {
            getModule = Class.class.getMethod("getModule");
        } catch (NoSuchMethodException legacyJava) {
            defineLegacy(bytes);
            return;
        }
        Class<?> moduleType = Class.forName("java.lang.Module");
        Object base = getModule.invoke(target);
        Object own = getModule.invoke(SandboxAgent.class);
        Map<String, Set<Object>> opens = Collections.singletonMap("sun.nio.fs", Collections.singleton(own));
        Instrumentation.class
                .getMethod("redefineModule", moduleType, Set.class, Map.class, Map.class, Set.class, Map.class)
                .invoke(instrumentation, base, Collections.emptySet(), Collections.emptyMap(), opens,
                        Collections.emptySet(), Collections.emptyMap());
        Object lookup = MethodHandles.class.getMethod("privateLookupIn", Class.class, MethodHandles.Lookup.class)
                .invoke(null, target, MethodHandles.lookup());
        MethodHandles.Lookup.class.getMethod("defineClass", byte[].class).invoke(lookup, (Object) bytes);
    }

    private static void defineLegacy(byte[] bytes) throws Exception {
        Class<?> type = Class.forName("sun.misc.Unsafe");
        Field field = type.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        type.getMethod("defineClass", String.class, byte[].class, int.class, int.class, ClassLoader.class,
                ProtectionDomain.class).invoke(field.get(null), REAL_PATH, bytes, 0, bytes.length, null, null);
    }

    private static byte[] read(String resource) throws IOException {
        try (InputStream in = SandboxAgent.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("missing " + resource);
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            for (int count = in.read(buffer); count >= 0; count = in.read(buffer)) {
                out.write(buffer, 0, count);
            }
            return out.toByteArray();
        }
    }
}
