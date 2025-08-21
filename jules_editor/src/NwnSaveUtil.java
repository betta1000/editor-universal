import java.nio.charset.StandardCharsets;

/**
 * NwnSaveUtil provides utility methods for handling Neverwinter Nights .sav files.
 * The primary function is to locate and extract the 'Module.IFO' GFF data
 * from within the ERF container format of the .sav file.
 */
public class NwnSaveUtil {

    /**
     * Finds the starting offset of the GFF data block within a NWN .sav file's byte data.
     * It does this by searching for the "Module.IFO" resource entry, which contains the GFF data.
     * @param savFileData The byte array of the entire .sav file.
     * @return The starting offset of the GFF data, or -1 if not found.
     */
    public static int findGffOffsetInSav(byte[] savFileData) {
        // A simple string search is used to find the Module.IFO entry.
        // This is a basic but effective heuristic for this specific file type.
        String fileAsString = new String(savFileData, StandardCharsets.US_ASCII).toLowerCase();

        int moduleIfoIndex = fileAsString.indexOf("module.ifo");
        if (moduleIfoIndex < 0) {
            System.err.println("Could not find 'Module.IFO' entry in the .sav file.");
            return -1;
        }

        // The GFF data ("GFF " signature) is expected to be near the "Module.IFO" string.
        // We search for the GFF signature starting from the position of "module.ifo".
        byte[] gffMagic = {'G', 'F', 'F', ' '};
        for (int i = moduleIfoIndex; i < savFileData.length - 4; i++) {
            if (savFileData[i] == gffMagic[0] && savFileData[i + 1] == gffMagic[1] &&
                savFileData[i + 2] == gffMagic[2] && savFileData[i + 3] == gffMagic[3]) {
                return i; // Return the offset where "GFF " starts.
            }
        }

        System.err.println("Found 'Module.IFO' but could not locate GFF signature nearby.");
        return -1;
    }
}
