package me.yeonjae.ovlo.adapter.out.media;

import me.yeonjae.ovlo.domain.media.model.MediaType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

import static org.assertj.core.api.Assertions.assertThat;

/** 업로드 사진·영상에서 위치·기기 정보를 지우고, 화면 표시에 필요한 방향·색 정보는 남기는지 검증한다. */
class MediaMetadataSanitizerTest {

    private static final String SECRET_DEVICE = "SECRETCAM-SN12345";
    private static final String SECRET_GEO = "+37.5665+126.9780/";
    private final MediaContentAdapter adapter = new MediaContentAdapter();

    // ---------- JPEG ----------

    @Test
    @DisplayName("JPEG: EXIF 의 GPS·기기 정보와 XMP·주석·꼬리 데이터를 지우고, 방향·ICC 색 정보는 남긴다")
    void jpegStripsLocationAndDeviceButKeepsOrientationAndColor() throws Exception {
        byte[] plain = jpeg();
        byte[] icc = segment(0xE2, concat("ICC_PROFILE\0".getBytes(StandardCharsets.US_ASCII), new byte[]{1, 1}, "PROFILEDATA".getBytes(StandardCharsets.US_ASCII)));
        byte[] exif = segment(0xE1, exifWithOrientationDeviceAndGps(6));
        byte[] xmp = segment(0xE1, concat("http://ns.adobe.com/xap/1.0/\0".getBytes(StandardCharsets.US_ASCII), ("<exif:GPSLatitude>" + SECRET_GEO + "</exif:GPSLatitude>").getBytes(StandardCharsets.US_ASCII)));
        byte[] comment = segment(0xFE, SECRET_DEVICE.getBytes(StandardCharsets.US_ASCII));
        byte[] trailer = concat(new byte[]{(byte) 0xFF, (byte) 0xD8}, SECRET_GEO.getBytes(StandardCharsets.US_ASCII));
        byte[] input = concat(insertAfterApp0(plain, concat(exif, xmp, icc, comment)), trailer);

        byte[] out = adapter.validate(input, MediaType.IMAGE_JPEG);

        String text = new String(out, StandardCharsets.ISO_8859_1);
        assertThat(text).doesNotContain(SECRET_DEVICE).doesNotContain(SECRET_GEO).doesNotContain("GPS");
        assertThat(text).contains("ICC_PROFILE").contains("PROFILEDATA");
        assertThat(MediaMetadataSanitizer.jpegOrientation(out)).isEqualTo(6);
        assertThat(new String(out, StandardCharsets.ISO_8859_1).split("Exif\0\0", -1)).hasSize(2); // EXIF 는 정확히 하나
        assertThat(ImageIO.read(new ByteArrayInputStream(out)).getWidth()).isEqualTo(3);
        assertThat(out[out.length - 2] & 0xFF).isEqualTo(0xFF);
        assertThat(out[out.length - 1] & 0xFF).isEqualTo(0xD9);
    }

    @Test
    @DisplayName("JPEG: 방향이 기본값(1)이면 EXIF 를 새로 넣지 않고, 메타데이터가 없는 사진은 바이트가 그대로다")
    void jpegWithoutRotationGetsNoExifAndPlainJpegIsUnchanged() throws Exception {
        byte[] plain = jpeg();
        assertThat(adapter.validate(plain, MediaType.IMAGE_JPEG)).isEqualTo(plain);

        byte[] withExif = insertAfterApp0(plain, segment(0xE1, exifWithOrientationDeviceAndGps(1)));
        byte[] out = adapter.validate(withExif, MediaType.IMAGE_JPEG);

        assertThat(new String(out, StandardCharsets.ISO_8859_1)).doesNotContain("Exif").doesNotContain(SECRET_DEVICE);
        assertThat(MediaMetadataSanitizer.jpegOrientation(out)).isEqualTo(1);
    }

    @Test
    @DisplayName("JPEG: 진행형(progressive)처럼 스캔이 여러 개여도 스캔 사이 세그먼트를 따라가 끝까지 보존한다")
    void progressiveJpegSurvives() throws Exception {
        var writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        var params = writer.getDefaultWriteParam();
        params.setProgressiveMode(javax.imageio.ImageWriteParam.MODE_DEFAULT);
        var image = new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 40; x++) for (int y = 0; y < 30; y++) image.setRGB(x, y, (x * 6) << 16 | (y * 8) << 8);
        var bytes = new ByteArrayOutputStream();
        try (var ios = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(ios);
            writer.write(null, new javax.imageio.IIOImage(image, null, null), params);
        }
        byte[] progressive = insertAfterApp0(bytes.toByteArray(), segment(0xE1, exifWithOrientationDeviceAndGps(3)));

        byte[] out = adapter.validate(progressive, MediaType.IMAGE_JPEG);

        var decoded = ImageIO.read(new ByteArrayInputStream(out));
        assertThat(decoded.getWidth()).isEqualTo(40);
        assertThat(decoded.getHeight()).isEqualTo(30);
        assertThat(MediaMetadataSanitizer.jpegOrientation(out)).isEqualTo(3);
        assertThat(new String(out, StandardCharsets.ISO_8859_1)).doesNotContain(SECRET_DEVICE);
    }

    // ---------- PNG ----------

    @Test
    @DisplayName("PNG: eXIf·텍스트·시각 청크를 지우고 표시에 필요한 청크는 남긴다")
    void pngStripsExifAndTextChunks() throws Exception {
        var image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, 0x229944);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "png", bytes);
        byte[] png = bytes.toByteArray();
        byte[] extra = concat(
                chunk("pHYs", new byte[]{0, 0, 0x0B, 0x13, 0, 0, 0x0B, 0x13, 1}),
                chunk("eXIf", exifWithOrientationDeviceAndGps(1)),
                chunk("tEXt", ("Location\0" + SECRET_GEO).getBytes(StandardCharsets.ISO_8859_1)),
                chunk("iTXt", ("XML:com.adobe.xmp\0\0\0\0\0" + SECRET_DEVICE).getBytes(StandardCharsets.UTF_8)),
                chunk("tIME", new byte[]{0x07, (byte) 0xEA, 11, 28, 12, 0, 0}));
        byte[] input = concat(java.util.Arrays.copyOfRange(png, 0, 33), extra, java.util.Arrays.copyOfRange(png, 33, png.length),
                SECRET_GEO.getBytes(StandardCharsets.US_ASCII));

        byte[] out = adapter.validate(input, MediaType.IMAGE_PNG);

        String text = new String(out, StandardCharsets.ISO_8859_1);
        assertThat(text).doesNotContain(SECRET_GEO).doesNotContain(SECRET_DEVICE).doesNotContain("eXIf").doesNotContain("tIME");
        assertThat(text).contains("pHYs");
        assertThat(ImageIO.read(new ByteArrayInputStream(out)).getRGB(1, 1)).isEqualTo(image.getRGB(1, 1));
    }

    // ---------- MP4 ----------

    @Test
    @DisplayName("MP4: 촬영 위치(©xyz·Apple 위치 키)와 기기 정보를 같은 크기의 빈 상자로 바꿔 영상 데이터 위치는 그대로 둔다")
    void mp4BlanksLocationAndDeviceBoxesInPlace() {
        byte[] ftyp = box("ftyp", concat("isom".getBytes(StandardCharsets.US_ASCII), new byte[]{0, 0, 2, 0}, "isomiso2mp41".getBytes(StandardCharsets.US_ASCII)));
        byte[] udta = box("udta", concat(
                box("©xyz", concat(new byte[]{0, 18, 0x15, (byte) 0xC7}, SECRET_GEO.getBytes(StandardCharsets.US_ASCII))),
                box("©nam", "my trip".getBytes(StandardCharsets.US_ASCII))));
        byte[] keys = box("keys", concat(new byte[]{0, 0, 0, 0}, intBytes(3),
                keyEntry("com.apple.quicktime.location.ISO6709"),
                keyEntry("com.apple.quicktime.model"),
                keyEntry("com.apple.quicktime.creationdate")));
        byte[] ilst = box("ilst", concat(
                rawBox(intBytes(1), box("data", concat(new byte[]{0, 0, 0, 1, 0, 0, 0, 0}, SECRET_GEO.getBytes(StandardCharsets.US_ASCII)))),
                rawBox(intBytes(2), box("data", concat(new byte[]{0, 0, 0, 1, 0, 0, 0, 0}, SECRET_DEVICE.getBytes(StandardCharsets.US_ASCII)))),
                rawBox(intBytes(3), box("data", concat(new byte[]{0, 0, 0, 1, 0, 0, 0, 0}, "2026-11-28".getBytes(StandardCharsets.US_ASCII))))));
        byte[] meta = box("meta", concat(box("hdlr", new byte[24]), keys, ilst));
        byte[] moov = box("moov", concat(box("mvhd", new byte[100]), udta, meta));
        byte[] mdat = box("mdat", "VIDEODATA".getBytes(StandardCharsets.US_ASCII));
        byte[] input = concat(ftyp, moov, mdat);

        byte[] out = adapter.validate(input, MediaType.VIDEO_MP4);

        String text = new String(out, StandardCharsets.ISO_8859_1);
        assertThat(out).hasSameSizeAs(input);
        assertThat(text).doesNotContain(SECRET_GEO).doesNotContain(SECRET_DEVICE).doesNotContain("©xyz");
        assertThat(text).contains("my trip").contains("2026-11-28").contains("VIDEODATA");
        assertThat(text.indexOf("VIDEODATA")).isEqualTo(new String(input, StandardCharsets.ISO_8859_1).indexOf("VIDEODATA"));
    }

    // ---------- fixtures ----------

    private static byte[] jpeg() throws Exception {
        var image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", bytes);
        return bytes.toByteArray();
    }

    /** SOI 와 APP0(JFIF) 바로 뒤에 세그먼트를 끼운다. */
    private static byte[] insertAfterApp0(byte[] jpeg, byte[] segments) {
        int app0Len = ((jpeg[4] & 0xFF) << 8) | (jpeg[5] & 0xFF);
        int at = 4 + app0Len;
        return concat(java.util.Arrays.copyOfRange(jpeg, 0, at), segments, java.util.Arrays.copyOfRange(jpeg, at, jpeg.length));
    }

    private static byte[] segment(int marker, byte[] payload) {
        int len = payload.length + 2;
        return concat(new byte[]{(byte) 0xFF, (byte) marker, (byte) (len >> 8), (byte) len}, payload);
    }

    /** 빅엔디언 TIFF: IFD0 = Orientation, Make, GPSInfo 포인터 → GPS IFD(위도 참조 N). */
    private static byte[] exifWithOrientationDeviceAndGps(int orientation) {
        byte[] make = (SECRET_DEVICE + "\0").getBytes(StandardCharsets.US_ASCII);
        int ifd0 = 8, ifd0Size = 2 + 3 * 12 + 4;
        int makeAt = ifd0 + ifd0Size;
        int gpsAt = makeAt + make.length;
        ByteBuffer b = ByteBuffer.allocate(gpsAt + 2 + 12 + 4);
        b.put("MM".getBytes(StandardCharsets.US_ASCII)).putShort((short) 42).putInt(ifd0);
        b.putShort((short) 3);
        b.putShort((short) 0x0112).putShort((short) 3).putInt(1).putShort((short) orientation).putShort((short) 0);
        b.putShort((short) 0x010F).putShort((short) 2).putInt(make.length).putInt(makeAt);
        b.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(gpsAt);
        b.putInt(0);
        b.put(make);
        b.putShort((short) 1);
        b.putShort((short) 0x0001).putShort((short) 2).putInt(2).put(new byte[]{'N', 0, 0, 0});
        b.putInt(0);
        return concat("Exif\0\0".getBytes(StandardCharsets.US_ASCII), b.array());
    }

    private static byte[] chunk(String type, byte[] data) {
        byte[] t = type.getBytes(StandardCharsets.US_ASCII);
        var crc = new CRC32();
        crc.update(t);
        crc.update(data);
        return concat(intBytes(data.length), t, data, intBytes((int) crc.getValue()));
    }

    private static byte[] box(String type, byte[] payload) {
        return rawBox(type.getBytes(StandardCharsets.ISO_8859_1), payload);
    }

    private static byte[] rawBox(byte[] type, byte[] payload) {
        return concat(intBytes(8 + payload.length), type, payload);
    }

    private static byte[] keyEntry(String key) {
        byte[] k = key.getBytes(StandardCharsets.US_ASCII);
        return concat(intBytes(8 + k.length), "mdta".getBytes(StandardCharsets.US_ASCII), k);
    }

    private static byte[] intBytes(int v) {
        return ByteBuffer.allocate(4).putInt(v).array();
    }

    private static byte[] concat(byte[]... parts) {
        var out = new ByteArrayOutputStream();
        for (byte[] p : parts) out.writeBytes(p);
        return out.toByteArray();
    }
}
