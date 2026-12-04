package ru.bloodstaff.client.gui;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.zip.GZIPInputStream;

/** One verified, losslessly decoded font shared by AWT and Minecraft's TTF provider. */
public final class BundledCjkFont {
    public static final String RESOURCE = "/assets/bloodstaff/font/cjk.ttf.gz";
    public static final String SHA256 = "5e3bd6d9f99771921082a8d48dbb5a38e346da56e128f94162f9999ae69989dd";
    public static final int LENGTH = 21_689_056;
    private static volatile byte[] decoded;
    private BundledCjkFont() { }

    /** Each caller gets an independent cursor; decoded bytes never escape as a mutable array. */
    public static InputStream open() throws IOException {
        byte[] result = decoded;
        if (result == null) synchronized (BundledCjkFont.class) {
            result = decoded;
            if (result == null) {
                try (InputStream resource = BundledCjkFont.class.getResourceAsStream(RESOURCE)) {
                    if (resource == null) throw new IOException("Missing bundled CJK font " + RESOURCE);
                    result = decode(resource);
                }
                decoded = result;
            }
        }
        return new ByteArrayInputStream(result);
    }

    static byte[] decode(InputStream source) throws IOException {
        // A bounded decoder prevents damaged headers from requesting arbitrary memory.
        try (var xz = new GZIPInputStream(source)) {
            byte[] bytes = xz.readNBytes(LENGTH + 1);
            if (bytes.length != LENGTH || xz.read() != -1)
                throw new IOException("Bundled CJK font length mismatch");
            try {
                String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
                if (!SHA256.equals(hash)) throw new IOException("Bundled CJK font checksum mismatch");
            } catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
            return bytes;
        }
    }
}
