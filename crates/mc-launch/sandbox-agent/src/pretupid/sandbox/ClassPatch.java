package pretupid.sandbox;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;

final class ClassPatch {
    private static final int UTF8 = 1;
    private static final int LONG = 5;
    private static final int DOUBLE = 6;
    private static final int CLASS = 7;
    private static final int METHOD = 10;
    private static final int POOL_COUNT = 8;
    private static final int POOL_START = 10;
    private static final byte SIPUSH = 0x11;
    private static final byte IRETURN = (byte) 0xac;

    private final byte[] bytes;
    private final int[] constants;
    private final int poolEnd;

    ClassPatch(byte[] bytes) {
        this.bytes = bytes.clone();
        this.constants = new int[unsigned(POOL_COUNT)];
        int position = POOL_START;
        for (int index = 1; index < constants.length; index++) {
            constants[index] = position;
            int tag = bytes[position];
            position += 1 + constantSize(position);
            if (tag == LONG || tag == DOUBLE) {
                index++;
            }
        }
        this.poolEnd = position;
    }

    byte[] redirect(String owner, String method, String replacement) throws IOException {
        int added = constants.length;
        boolean found = false;
        for (int offset : constants) {
            if (offset == 0 || bytes[offset] != METHOD) {
                continue;
            }
            int ownerName = unsigned(constants[unsigned(offset + 1)] + 1);
            int methodName = unsigned(constants[unsigned(offset + 3)] + 1);
            if (owner.equals(text(ownerName)) && method.equals(text(methodName))) {
                bytes[offset + 1] = (byte) (added + 1 >>> 8);
                bytes[offset + 2] = (byte) (added + 1);
                found = true;
            }
        }
        if (!found) {
            return null;
        }
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(result);
        out.write(bytes, 0, POOL_COUNT);
        out.writeShort(added + 2);
        out.write(bytes, POOL_START, poolEnd - POOL_START);
        out.writeByte(UTF8);
        out.writeUTF(replacement);
        out.writeByte(CLASS);
        out.writeShort(added);
        out.write(bytes, poolEnd, bytes.length - poolEnd);
        return result.toByteArray();
    }

    byte[] answer(String method, String descriptor, short value) throws IOException {
        int position = poolEnd + 6;
        position += 2 + 2 * unsigned(position);
        position = skipMembers(position);
        int methods = unsigned(position);
        position += 2;
        for (int index = 0; index < methods; index++) {
            boolean wanted = method.equals(text(unsigned(position + 2)))
                    && descriptor.equals(text(unsigned(position + 4)));
            int attributes = unsigned(position + 6);
            position += 8;
            for (int attribute = 0; attribute < attributes; attribute++) {
                int end = position + 6 + length(position + 2);
                if (wanted && "Code".equals(text(unsigned(position)))) {
                    return withCode(position, end, value);
                }
                position = end;
            }
        }
        return null;
    }

    private byte[] withCode(int start, int end, short value) throws IOException {
        int locals = unsigned(start + 8);
        ByteArrayOutputStream result = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(result);
        out.write(bytes, 0, start + 2);
        out.writeInt(16);
        out.writeShort(1);
        out.writeShort(locals);
        out.writeInt(4);
        out.writeByte(SIPUSH);
        out.writeShort(value);
        out.writeByte(IRETURN);
        out.writeShort(0);
        out.writeShort(0);
        out.write(bytes, end, bytes.length - end);
        return result.toByteArray();
    }

    private int skipMembers(int position) {
        int members = unsigned(position);
        position += 2;
        for (int index = 0; index < members; index++) {
            int attributes = unsigned(position + 6);
            position += 8;
            for (int attribute = 0; attribute < attributes; attribute++) {
                position += 6 + length(position + 2);
            }
        }
        return position;
    }

    private int constantSize(int position) {
        switch (bytes[position]) {
            case UTF8:
                return 2 + unsigned(position + 1);
            case CLASS:
            case 8:
            case 16:
            case 19:
            case 20:
                return 2;
            case 15:
                return 3;
            case LONG:
            case DOUBLE:
                return 8;
            default:
                return 4;
        }
    }

    private int unsigned(int position) {
        return (bytes[position] & 0xff) << 8 | bytes[position + 1] & 0xff;
    }

    private int length(int position) {
        return unsigned(position) << 16 | unsigned(position + 2);
    }

    private String text(int constant) throws IOException {
        int start = constants[constant] + 1;
        byte[] encoded = Arrays.copyOfRange(bytes, start, start + 2 + unsigned(start));
        return new DataInputStream(new ByteArrayInputStream(encoded)).readUTF();
    }
}
