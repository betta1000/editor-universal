/*
 * File: GFFParser.java
 * Description: This class handles the logic for parsing and editing
 * BioWare GFF (Generic File Format) V3.2 files, like the .bic files
 * from Neverwinter Nights.
 *
 * VERSION 3: Now searches for both "BIC " and "GFF " headers to support
 * different container types like PS4 saves.
 */
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.FileChannel;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

public class GFFParser {

    // Using records (Java 16+) for immutable data structures.
    record GffHeader(String fileType, String fileVersion, int structOffset, int structCount, int fieldOffset, int fieldCount, int labelOffset, int labelCount) {}
    record GffField(int type, int labelIndex, int dataOrOffset) {}

    private Path filePath; // Can be null if parsing from byte array
    private GffHeader header;
    private final List<GffField> fields = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private int gffStartOffset = 0; // Will store the starting position of the GFF data
    private byte[] gffData; // Holds the raw GFF data for in-memory operations

    public GFFParser(String filePath) {
        this.filePath = Paths.get(filePath);
    }

    public String getFilePath() {
        return filePath != null ? filePath.toString() : null;
    }

    public GFFParser(byte[] gffData) {
        this.filePath = null;
        this.gffData = gffData;
    }

    /**
     * Finds the start of the character data within a larger file.
     * @param buffer The ByteBuffer containing the entire file's data.
     * @return The offset where the header starts, or -1 if not found.
     */
    private int findHeaderStartOffset(ByteBuffer buffer) {
        // First, try to find "BIC " which is common for character files.
        byte[] bicMagic = {'B', 'I', 'C', ' '};
        for (int i = 0; i < buffer.limit() - 4; i++) {
            if (buffer.get(i) == bicMagic[0] && buffer.get(i + 1) == bicMagic[1] &&
                buffer.get(i + 2) == bicMagic[2] && buffer.get(i + 3) == bicMagic[3]) {
                return i;
            }
        }
        // If not found, fall back to the standard "GFF "
        byte[] gffMagic = {'G', 'F', 'F', ' '};
        for (int i = 0; i < buffer.limit() - 4; i++) {
            if (buffer.get(i) == gffMagic[0] && buffer.get(i + 1) == gffMagic[1] &&
                buffer.get(i + 2) == gffMagic[2] && buffer.get(i + 3) == gffMagic[3]) {
                return i;
            }
        }
        return -1; // If neither is found, fail.
    }

    /**
     * Parses the GFF data. If the parser was created with a file path, it reads the file.
     * If it was created with a byte array, it uses that data.
     */
    public void parse() throws IOException {
        if (filePath != null) {
            parseFromFile(0);
        } else if (gffData != null) {
            parseFromByteArray();
        } else {
            throw new IllegalStateException("Parser was not initialized with a file path or data.");
        }
    }

    /**
     * Parses GFF data from the file, starting the GFF search from a specific offset.
     * @param searchOffset The offset from which to start looking for the GFF header.
     */
    public void parseFromFile(int searchOffset) throws IOException {
        try (FileChannel fc = FileChannel.open(filePath, StandardOpenOption.READ)) {
            ByteBuffer buffer = ByteBuffer.allocate((int) fc.size());
            buffer.order(ByteOrder.LITTLE_ENDIAN);
            fc.read(buffer);
            buffer.flip();
            buffer.position(searchOffset);
            parseBuffer(buffer);
        }
    }

    private void parseFromByteArray() throws IOException {
        ByteBuffer buffer = ByteBuffer.wrap(gffData);
        buffer.order(ByteOrder.LITTLE_ENDIAN);
        parseBuffer(buffer);
    }

    private void parseBuffer(ByteBuffer buffer) throws IOException {
        this.gffStartOffset = findHeaderStartOffset(buffer);
        if (this.gffStartOffset == -1) {
            throw new IOException("No se encontro una cabecera GFF o BIC valida en el archivo.");
        }
        buffer.position(this.gffStartOffset);

        byte[] typeBytes = new byte[4];
        buffer.get(typeBytes);
        byte[] versionBytes = new byte[4];
        buffer.get(versionBytes);
        header = new GffHeader(
            new String(typeBytes).trim(),
            new String(versionBytes).trim(),
            buffer.getInt(),
            buffer.getInt(),
            buffer.getInt(),
            buffer.getInt(),
            buffer.getInt(),
            buffer.getInt()
        );

        buffer.position(this.gffStartOffset + header.labelOffset());
        for (int i = 0; i < header.labelCount(); i++) {
            byte[] labelBytes = new byte[16];
            buffer.get(labelBytes);
            labels.add(new String(labelBytes).trim());
        }

        buffer.position(this.gffStartOffset + header.fieldOffset());
        for (int i = 0; i < header.fieldCount(); i++) {
            fields.add(new GffField(buffer.getInt(), buffer.getInt(), buffer.getInt()));
        }

        System.out.println("Archivo parseado exitosamente: " + header.fileType() + " " + header.fileVersion());
    }

    public long findFieldDataOffset(String labelName) {
        int labelIndex = labels.indexOf(labelName);
        if (labelIndex == -1) {
            return -1; // Not found
        }
        for (int i = 0; i < fields.size(); i++) {
            if (fields.get(i).labelIndex() == labelIndex) {
                // The offset of the field's value is 8 bytes into the field structure
                return (long)this.gffStartOffset + header.fieldOffset() + (i * 12L) + 8L;
            }
        }
        return -1; // Not found
    }

    public Integer getFieldValue(String labelName) {
        int labelIndex = labels.indexOf(labelName);
        if (labelIndex == -1) return null;

        for (GffField field : fields) {
            if (field.labelIndex() == labelIndex) {
                // For simple numeric types, the value is stored directly in dataOrOffset
                return field.dataOrOffset();
            }
        }
        return null;
    }

    public Integer getFieldType(String labelName) {
        int labelIndex = labels.indexOf(labelName);
        if (labelIndex == -1) return null;

        for (GffField field : fields) {
            if (field.labelIndex() == labelIndex) {
                return field.type();
            }
        }
        return null;
    }

    public static void modifyFieldAtOffset(String filePath, long offset, int type, int newValue) throws IOException {
        try (RandomAccessFile raf = new RandomAccessFile(filePath, "rw")) {
            raf.seek(offset);
            // Write value based on GFF field type
            switch (type) {
                case 0: // UINT8
                case 1: // CHAR
                    raf.write(newValue);
                    break;
                case 2: // UINT16
                case 3: // INT16
                    // Write as 2-byte little-endian
                    raf.write(newValue & 0xFF);
                    raf.write((newValue >> 8) & 0xFF);
                    break;
                case 4: // UINT32
                case 5: // INT32
                    // Write as 4-byte little-endian
                    raf.writeInt(Integer.reverseBytes(newValue));
                    break;
                default:
                    throw new IOException("Unsupported field type for writing: " + type);
            }
        }
    }
}
