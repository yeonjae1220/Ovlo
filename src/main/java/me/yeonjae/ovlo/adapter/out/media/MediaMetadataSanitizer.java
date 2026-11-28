package me.yeonjae.ovlo.adapter.out.media;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * 업로드한 사진·영상에서 촬영 위치와 기기 식별 정보를 지운다(개인정보처리방침 11항).
 * 화질을 건드리지 않도록 다시 인코딩하지 않고 메타데이터 구획만 걷어 낸다.
 * <ul>
 *   <li>JPEG: APP1(EXIF·XMP)·APP3~APP13·APP15·COM 과 EOI 뒤 꼬리 데이터를 버리고, 방향 값은 최소 EXIF 로 다시 넣는다.
 *       APP0(JFIF)·APP2 ICC·APP14(Adobe 색 변환)는 표시에 필요해 남긴다.</li>
 *   <li>PNG: eXIf·tEXt·zTXt·iTXt·tIME 청크와 IEND 뒤 데이터를 버린다.</li>
 *   <li>MP4: 위치(©xyz·loci·Apple location 키)와 기기(©mak·©mod·Apple make/model/software 키) 상자를 같은 크기의
 *       'free' 상자로 바꾸고 내용을 0 으로 채운다. 크기가 그대로라 영상 데이터 오프셋(stco)이 깨지지 않는다.</li>
 * </ul>
 * 위치 기능을 나중에 넣더라도 사진 속 메타데이터가 아니라 이용자가 동의하고 고른 값을 따로 저장해야 한다.
 */
final class MediaMetadataSanitizer {

    private MediaMetadataSanitizer() {}

    // ---------------------------------------------------------------- JPEG

    private static final int SOI = 0xD8, EOI = 0xD9, SOS = 0xDA, APP0 = 0xE0, APP1 = 0xE1, APP2 = 0xE2, APP14 = 0xEE, COM = 0xFE;
    private static final byte[] ICC_ID = "ICC_PROFILE\0".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] EXIF_ID = "Exif\0\0".getBytes(StandardCharsets.US_ASCII);
    private static final int ORIENTATION_TAG = 0x0112;

    static byte[] jpeg(byte[] data) {
        if (data.length < 4 || u8(data, 0) != 0xFF || u8(data, 1) != SOI) throw invalid();
        var out = new ByteArrayOutputStream(data.length);
        out.write(0xFF);
        out.write(SOI);
        int orientation = jpegOrientation(data);
        boolean orientationWritten = orientation == 1;
        int pos = 2;
        while (true) {
            pos = skipFill(data, pos);
            int marker = u8(data, pos + 1);
            if (!orientationWritten && marker != APP0) {
                out.writeBytes(orientationExif(orientation)); // JFIF(APP0) 바로 뒤에 한 번만 넣는다.
                orientationWritten = true;
            }
            if (marker == EOI) {
                out.write(0xFF);
                out.write(EOI);
                return out.toByteArray(); // EOI 뒤(다중 사진·제조사 꼬리)는 버린다.
            }
            int len = u16(data, pos + 2);
            int end = pos + 2 + len;
            if (len < 2 || end > data.length) throw invalid();
            if (keepJpegSegment(marker, data, pos + 4, end)) out.write(data, pos, end - pos);
            pos = end;
            if (marker == SOS) pos = copyEntropyData(data, pos, out);
        }
    }

    /** 표시에 필요한 APP0·ICC·Adobe 와 이미지 구조 세그먼트만 남긴다. */
    private static boolean keepJpegSegment(int marker, byte[] data, int payload, int end) {
        if (marker == APP0 || marker == APP14) return true;
        if (marker == APP2) return startsWith(data, payload, ICC_ID); // MPF(다중 사진 목차)는 꼬리를 버리므로 함께 버린다.
        if (marker >= APP1 && marker <= 0xEF) return false;
        return marker != COM;
    }

    /** SOS 뒤 압축 데이터를 다음 마커 직전까지 복사한다. FF00(바이트 채움)과 RSTn 은 데이터의 일부다. */
    private static int copyEntropyData(byte[] data, int pos, ByteArrayOutputStream out) {
        int start = pos;
        while (pos + 1 < data.length) {
            if (u8(data, pos) == 0xFF) {
                int next = u8(data, pos + 1);
                if (next != 0x00 && next != 0xFF && !(next >= 0xD0 && next <= 0xD7)) break;
            }
            pos++;
        }
        if (pos + 1 >= data.length) throw invalid();
        out.write(data, start, pos - start);
        return pos;
    }

    private static int skipFill(byte[] data, int pos) {
        if (pos + 1 >= data.length || u8(data, pos) != 0xFF) throw invalid();
        while (pos + 1 < data.length && u8(data, pos + 1) == 0xFF) pos++;
        if (pos + 1 >= data.length) throw invalid();
        return pos;
    }

    /** TIFF IFD0 의 Orientation(0x0112). 읽을 수 없으면 기본값 1. */
    private static int exifOrientation(byte[] data, int tiff, int end) {
        try {
            if (tiff + 8 > end) return 1;
            boolean little = data[tiff] == 'I' && data[tiff + 1] == 'I';
            if (!little && !(data[tiff] == 'M' && data[tiff + 1] == 'M')) return 1;
            int ifd = tiff + readInt(data, tiff + 4, little);
            if (ifd < tiff || ifd + 2 > end) return 1;
            int count = readShort(data, ifd, little);
            for (int i = 0; i < count; i++) {
                int entry = ifd + 2 + i * 12;
                if (entry + 12 > end) return 1;
                if (readShort(data, entry, little) == ORIENTATION_TAG && readShort(data, entry + 2, little) == 3) {
                    int value = readShort(data, entry + 8, little);
                    return value >= 1 && value <= 8 ? value : 1;
                }
            }
        } catch (IndexOutOfBoundsException ignored) {
            // 깨진 EXIF 는 방향 정보 없이 처리한다(EXIF 자체는 어차피 버린다).
        }
        return 1;
    }

    /** 방향 태그 하나만 담은 APP1 EXIF(빅엔디언). */
    private static byte[] orientationExif(int orientation) {
        byte[] tiff = {'M', 'M', 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, 0, 0, 0, 0};
        int len = 2 + EXIF_ID.length + tiff.length;
        var out = new ByteArrayOutputStream();
        out.writeBytes(new byte[]{(byte) 0xFF, (byte) APP1, (byte) (len >> 8), (byte) len});
        out.writeBytes(EXIF_ID);
        out.writeBytes(tiff);
        return out.toByteArray();
    }

    /** 첫 EXIF 의 방향 값(없으면 1). */
    static int jpegOrientation(byte[] data) {
        int pos = 2;
        while (pos + 4 <= data.length && u8(data, pos) == 0xFF) {
            int marker = u8(data, pos + 1);
            if (marker == SOS || marker == EOI) break;
            int end = pos + 2 + u16(data, pos + 2);
            if (marker == APP1 && startsWith(data, pos + 4, EXIF_ID)) return exifOrientation(data, pos + 4 + EXIF_ID.length, end);
            pos = end;
        }
        return 1;
    }

    // ---------------------------------------------------------------- PNG

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final Set<String> PNG_DROP = Set.of("eXIf", "tEXt", "zTXt", "iTXt", "tIME");

    static byte[] png(byte[] data) {
        if (!startsWith(data, 0, PNG_SIGNATURE)) throw invalid();
        var out = new ByteArrayOutputStream(data.length);
        out.writeBytes(PNG_SIGNATURE);
        int pos = PNG_SIGNATURE.length;
        while (pos + 12 <= data.length) {
            long len = readInt(data, pos, false) & 0xFFFFFFFFL;
            long end = pos + 12 + len;
            if (end > data.length) throw invalid();
            String type = new String(data, pos + 4, 4, StandardCharsets.US_ASCII);
            if (!PNG_DROP.contains(type)) out.write(data, pos, (int) (end - pos));
            pos = (int) end;
            if (type.equals("IEND")) return out.toByteArray(); // IEND 뒤 데이터는 버린다.
        }
        throw invalid();
    }

    // ---------------------------------------------------------------- MP4

    private static final Set<String> MP4_CONTAINERS = Set.of("moov", "trak", "mdia", "minf", "udta", "edts");
    private static final Set<String> MP4_BLANK = Set.of("©xyz", "loci", "©mak", "©mod");
    private static final byte[] FREE = "free".getBytes(StandardCharsets.US_ASCII);

    static byte[] mp4(byte[] data) {
        byte[] out = Arrays.copyOf(data, data.length);
        walkMp4(out, 0, out.length);
        return out;
    }

    private static void walkMp4(byte[] d, int pos, int end) {
        while (pos + 8 <= end) {
            long size = readInt(d, pos, false) & 0xFFFFFFFFL;
            int header = 8;
            if (size == 1) {
                if (pos + 16 > end) throw invalid();
                size = readLong(d, pos + 8);
                header = 16;
            } else if (size == 0) {
                size = end - pos;
            }
            if (size < header || pos + size > end) throw invalid();
            int boxEnd = (int) (pos + size);
            String type = new String(d, pos + 4, 4, StandardCharsets.ISO_8859_1);
            if (MP4_BLANK.contains(type)) blank(d, pos, header, boxEnd);
            else if (MP4_CONTAINERS.contains(type)) walkMp4(d, pos + header, boxEnd);
            else if (type.equals("meta")) walkMeta(d, pos + header, boxEnd);
            pos = boxEnd;
        }
    }

    /** ISO meta 는 version/flags 4바이트 뒤에 자식이, QuickTime meta 는 바로 자식(hdlr)이 온다. */
    private static void walkMeta(byte[] d, int pos, int end) {
        int children = (pos + 8 <= end && new String(d, pos + 4, 4, StandardCharsets.ISO_8859_1).equals("hdlr")) ? pos : pos + 4;
        Set<Integer> sensitiveKeys = new HashSet<>();
        int p = children;
        while (p + 8 <= end) {
            int size = readInt(d, p, false);
            if (size < 8 || p + size > end) throw invalid();
            if (new String(d, p + 4, 4, StandardCharsets.ISO_8859_1).equals("keys")) sensitiveKeys = sensitiveKeyIndexes(d, p + 8, p + size);
            p += size;
        }
        p = children;
        while (p + 8 <= end) {
            int size = readInt(d, p, false);
            String type = new String(d, p + 4, 4, StandardCharsets.ISO_8859_1);
            if (type.equals("ilst")) blankIlstItems(d, p + 8, p + size, sensitiveKeys);
            else if (MP4_BLANK.contains(type)) blank(d, p, 8, p + size);
            p += size;
        }
    }

    private static Set<Integer> sensitiveKeyIndexes(byte[] d, int pos, int end) {
        Set<Integer> found = new HashSet<>();
        if (pos + 8 > end) return found;
        int count = readInt(d, pos + 4, false);
        int p = pos + 8;
        for (int index = 1; index <= count && p + 8 <= end; index++) {
            int size = readInt(d, p, false);
            if (size < 8 || p + size > end) throw invalid();
            String key = new String(d, p + 8, size - 8, StandardCharsets.UTF_8);
            if (key.startsWith("com.apple.quicktime.location") || key.equals("com.apple.quicktime.make")
                    || key.equals("com.apple.quicktime.model") || key.equals("com.apple.quicktime.software")) found.add(index);
            p += size;
        }
        return found;
    }

    private static void blankIlstItems(byte[] d, int pos, int end, Set<Integer> keys) {
        while (pos + 8 <= end) {
            int size = readInt(d, pos, false);
            if (size < 8 || pos + size > end) throw invalid();
            String type = new String(d, pos + 4, 4, StandardCharsets.ISO_8859_1);
            if (keys.contains(readInt(d, pos + 4, false)) || MP4_BLANK.contains(type)) blank(d, pos, 8, pos + size);
            pos += size;
        }
    }

    /** 상자 종류를 free 로 바꾸고 내용을 0 으로 채운다(크기는 그대로). */
    private static void blank(byte[] d, int pos, int header, int end) {
        System.arraycopy(FREE, 0, d, pos + 4, 4);
        Arrays.fill(d, pos + header, end, (byte) 0);
    }

    // ---------------------------------------------------------------- bytes

    private static IllegalArgumentException invalid() {
        return new IllegalArgumentException("Cannot read this file");
    }

    private static boolean startsWith(byte[] d, int at, byte[] prefix) {
        if (at < 0 || at + prefix.length > d.length) return false;
        for (int i = 0; i < prefix.length; i++) if (d[at + i] != prefix[i]) return false;
        return true;
    }

    private static int u8(byte[] d, int i) {
        if (i < 0 || i >= d.length) throw invalid();
        return d[i] & 0xFF;
    }

    private static int u16(byte[] d, int i) {
        return (u8(d, i) << 8) | u8(d, i + 1);
    }

    private static int readShort(byte[] d, int i, boolean little) {
        return little ? (d[i] & 0xFF) | (d[i + 1] & 0xFF) << 8 : (d[i] & 0xFF) << 8 | (d[i + 1] & 0xFF);
    }

    private static int readInt(byte[] d, int i, boolean little) {
        return little
                ? (d[i] & 0xFF) | (d[i + 1] & 0xFF) << 8 | (d[i + 2] & 0xFF) << 16 | (d[i + 3] & 0xFF) << 24
                : (d[i] & 0xFF) << 24 | (d[i + 1] & 0xFF) << 16 | (d[i + 2] & 0xFF) << 8 | (d[i + 3] & 0xFF);
    }

    private static long readLong(byte[] d, int i) {
        return ((long) readInt(d, i, false) << 32) | (readInt(d, i + 4, false) & 0xFFFFFFFFL);
    }
}
