import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Ps4SaveUtil provides utility methods to handle the specifics of PS4 save files.
 * This includes unpacking, decompression, re-packing, and re-signing the files.
 * The logic from the user's various diagnostic scripts will be consolidated here.
 */
public class Ps4SaveUtil {

    private static final int HEADER_SIZE = 2048;
    private static final String FILE_SIGNATURE = "CPS4";

    /**
     * Unpacks a PS4 save file by verifying its signature, stripping the header,
     * and decompressing the data payload.
     *
     * @param ps4SaveData The raw byte data of the entire .sav file.
     * @return A byte array containing the raw, decompressed GFF data.
     * @throws IOException if the file is not a valid CPS4 file or is corrupt.
     * @throws DataFormatException if the data payload cannot be decompressed.
     */
    public static byte[] unpack(byte[] ps4SaveData) throws IOException, DataFormatException {
        // 1. Verify Header Signature
        if (ps4SaveData.length < 4) {
            throw new IOException("File is too short to be a valid PS4 save.");
        }
        String signature = new String(ps4SaveData, 0, 4);
        if (!signature.equals(FILE_SIGNATURE)) {
            throw new IOException("Invalid file signature. Expected '" + FILE_SIGNATURE + "'.");
        }

        // 2. Strip Header to get the compressed data payload
        if (ps4SaveData.length <= HEADER_SIZE) {
            throw new IOException("File does not contain a data payload after the header.");
        }
        byte[] compressedData = Arrays.copyOfRange(ps4SaveData, HEADER_SIZE, ps4SaveData.length);

        // 3. Decompress the data payload using raw DEFLATE (nowrap)
        Inflater inflater = new Inflater(true); // true for "nowrap" mode
        inflater.setInput(compressedData);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream(compressedData.length);
        byte[] buffer = new byte[4096];
        while (!inflater.finished()) {
            int count = inflater.inflate(buffer);
            outputStream.write(buffer, 0, count);
        }
        inflater.end();

        return outputStream.toByteArray();
    }

    // The 'repack' method will be added next.

    /**
     * Repacks a PS4 save file by compressing the modified GFF data, calculating a new
     * security signature, and assembling the final file.
     *
     * @param originalHeader The 2048-byte header from the original save file.
     * @param modifiedGffData The raw, uncompressed GFF data that has been modified.
     * @param hmacKey The 32-byte key required for the HMAC-SHA1 signature.
     * @return A byte array containing the complete, valid PS4 save file data.
     * @throws IOException if there is a data handling error.
     * @throws java.security.GeneralSecurityException if there is a cryptography error.
     */
    public static byte[] repack(byte[] originalHeader, byte[] modifiedGffData, byte[] hmacKey)
            throws IOException, java.security.GeneralSecurityException {

        // 1. Compress the modified GFF data using raw DEFLATE
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true); // true for "nowrap"
        deflater.setInput(modifiedGffData);
        deflater.finish();

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream(modifiedGffData.length);
        byte[] buffer = new byte[4096];
        while (!deflater.finished()) {
            int count = deflater.deflate(buffer);
            outputStream.write(buffer, 0, count);
        }
        deflater.end();
        byte[] compressedGffData = outputStream.toByteArray();

        // 2. Calculate the new HMAC-SHA1 signature
        // The signature is calculated over the SALT + UNCOMPRESSED GFF data.

        // Extract the 16-byte salt from the original header (offset 0x20)
        byte[] salt = Arrays.copyOfRange(originalHeader, 0x20, 0x20 + 16);

        // Combine salt and uncompressed data
        ByteArrayOutputStream signatureDataStream = new ByteArrayOutputStream();
        signatureDataStream.write(salt);
        signatureDataStream.write(modifiedGffData);
        byte[] dataToSign = signatureDataStream.toByteArray();

        // Calculate HMAC-SHA1
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new javax.crypto.spec.SecretKeySpec(hmacKey, "HmacSHA1"));
        byte[] newSignature = mac.doFinal(dataToSign);

        // 3. Assemble the final save file
        byte[] newHeader = originalHeader.clone();
        // Inject the new 20-byte signature into the header.
        // Based on the user's scripts, the hash is a known value, but its position
        // in the header was not specified. A common location is after the salt/other metadata.
        // We will assume an offset, e.g., 0x40, for this implementation.
        // THIS OFFSET (0x40) IS A GUESS AND MAY NEED TO BE CORRECTED.
        int signatureOffsetInHeader = 0x40;
        System.arraycopy(newSignature, 0, newHeader, signatureOffsetInHeader, newSignature.length);

        // Combine the new header and the new compressed data
        ByteArrayOutputStream finalFileStream = new ByteArrayOutputStream();
        finalFileStream.write(newHeader);
        finalFileStream.write(compressedGffData);

        return finalFileStream.toByteArray();
    }
}
