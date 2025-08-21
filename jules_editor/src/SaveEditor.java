import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Universal Save Editor for NWN and PS4 games.
 * It uses helper utils to unpack proprietary formats and a GFFParser to edit the core data.
 */
public class SaveEditor extends JFrame {

    private GFFParser parser;
    private File currentFile;
    private byte[] originalPs4Data; // Store original raw PS4 save for repacking
    private File tempGffFile;       // Temp file for holding unpacked GFF data

    private final JTextField filePathField;
    private final JButton openButton;
    private final JButton saveButton;
    private final JLabel statusLabel;

    // Use a LinkedHashMap to maintain insertion order for the GUI layout.
    private final Map<String, JTextField> attributeFields = new LinkedHashMap<>();
    private final String[] attributeLabels = {
        "Strength", "Dexterity", "Constitution",
        "Intelligence", "Wisdom", "Charisma"
    };

    public SaveEditor() {
        setTitle("Universal Save Editor");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        // --- Main Panel ---
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
        add(mainPanel);

        // --- Top Panel for File Selection ---
        JPanel topPanel = new JPanel(new BorderLayout(5, 5));
        filePathField = new JTextField("Please open a save file...", 35);
        filePathField.setEditable(false);
        openButton = new JButton("Open File");
        topPanel.add(filePathField, BorderLayout.CENTER);
        topPanel.add(openButton, BorderLayout.EAST);
        mainPanel.add(topPanel, BorderLayout.NORTH);

        // --- Center Panel for Attributes ---
        JPanel attributesPanel = new JPanel(new GridLayout(0, 2, 10, 10));
        attributesPanel.setBorder(BorderFactory.createTitledBorder("Character Attributes"));
        for (String label : attributeLabels) {
            attributesPanel.add(new JLabel(label + ":", SwingConstants.RIGHT));
            JTextField textField = new JTextField(10);
            textField.setEnabled(false); // Disabled until a file is loaded
            attributeFields.put(label, textField);
            attributesPanel.add(textField);
        }
        mainPanel.add(attributesPanel, BorderLayout.CENTER);

        // --- Bottom Panel for Save and Status ---
        JPanel bottomPanel = new JPanel(new BorderLayout(10, 10));
        saveButton = new JButton("Save Changes");
        saveButton.setEnabled(false);
        statusLabel = new JLabel("Welcome!");
        statusLabel.setBorder(new EmptyBorder(5, 0, 0, 0));
        bottomPanel.add(saveButton, BorderLayout.WEST);
        bottomPanel.add(statusLabel, BorderLayout.CENTER);
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);

        // --- Action Listeners ---
        openButton.addActionListener(e -> openFile());
        saveButton.addActionListener(e -> saveChanges());

        pack(); // Adjust window size to fit all components
        setLocationRelativeTo(null); // Center on screen
    }

    private void openFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select a Save File");
        fileChooser.setFileFilter(new FileNameExtensionFilter("Supported Save Files", "sav", "bic"));

        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            currentFile = fileChooser.getSelectedFile();
            filePathField.setText(currentFile.getName());
            statusLabel.setText("Loading file...");
            saveButton.setEnabled(false);
            originalPs4Data = null; // Reset state on new file open
            if (tempGffFile != null) {
                tempGffFile.delete();
                tempGffFile = null;
            }

            try {
                byte[] fileData = Files.readAllBytes(currentFile.toPath());

                // Branching logic to handle different file types
                // Priority 1: Check for PS4 signature, as it's the most specific.
                if (fileData.length > 4 && new String(fileData, 0, 4).equals("CPS4")) {
                    statusLabel.setText("PS4 file detected. Unpacking...");
                    originalPs4Data = fileData; // Keep the original data for repacking
                    byte[] gffData = Ps4SaveUtil.unpack(originalPs4Data);

                    // The parser needs a file on disk to modify. We write the unpacked GFF to a temp file.
                    tempGffFile = File.createTempFile("unpacked_gff_", ".tmp");
                    tempGffFile.deleteOnExit(); // Ensure cleanup
                    Files.write(tempGffFile.toPath(), gffData);

                    parser = new GFFParser(tempGffFile.getAbsolutePath());
                    parser.parse();

                // Priority 2: Check for NWN .sav extension.
                } else if (currentFile.getName().toLowerCase().endsWith(".sav")) {
                    statusLabel.setText("NWN .sav file detected. Searching for GFF data...");
                    int gffOffset = NwnSaveUtil.findGffOffsetInSav(fileData);
                    if (gffOffset == -1) throw new IOException("Module.IFO GFF data not found.");

                    // The parser can read from an offset in the original file directly.
                    parser = new GFFParser(currentFile.getAbsolutePath());
                    parser.parseFromFile(gffOffset);

                // Default: Assume a standard .bic file.
                } else {
                    parser = new GFFParser(currentFile.getAbsolutePath());
                    parser.parse();
                }

                loadAttributes();
                saveButton.setEnabled(true);
                statusLabel.setText("File loaded successfully. Ready to edit.");

            } catch (Exception ex) {
                statusLabel.setText("Error: " + ex.getMessage());
                JOptionPane.showMessageDialog(this, "Could not read file: " + ex.getMessage(), "File Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void loadAttributes() {
        for (String label : attributeLabels) {
            JTextField textField = attributeFields.get(label);
            Integer value = parser.getFieldValue(label);
            if (value != null) {
                textField.setText(value.toString());
                textField.setEnabled(true);
            } else {
                textField.setText("N/A");
                textField.setEnabled(false);
            }
        }
    }

    private void saveChanges() {
        if (parser == null || currentFile == null) {
            JOptionPane.showMessageDialog(this, "No file open.", "Save Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        try {
            // Step 1: Apply changes from text fields to the underlying file.
            // For NWN files, this modifies the original file directly.
            // For PS4 files, this modifies the temporary GFF file.
            for (String label : attributeLabels) {
                JTextField textField = attributeFields.get(label);
                if (!textField.isEnabled()) continue;

                int newValue = Integer.parseInt(textField.getText());
                Integer type = parser.getFieldType(label);
                long offset = parser.findFieldDataOffset(label);

                if (type != null && offset != -1) {
                    GFFParser.modifyFieldAtOffset(parser.getFilePath(), offset, type, newValue);
                } else {
                    throw new IOException("Could not find field '" + label + "' to save.");
                }
            }

            // Step 2: If it was a PS4 file, perform the repack process.
            // This reads the modified temp file, repacks it, and writes to the original file path.
            if (originalPs4Data != null && tempGffFile != null) {
                statusLabel.setText("Repacking PS4 save file...");
                byte[] modifiedGffData = Files.readAllBytes(tempGffFile.toPath());

                // The user must provide a 'keystone' file in the same directory as the save.
                Path keyPath = Paths.get(currentFile.getParent(), "keystone");
                if (!Files.exists(keyPath)) {
                    throw new IOException("'keystone' file not found in the save directory. It is required for PS4 saves.");
                }
                byte[] hmacKey = Arrays.copyOfRange(Files.readAllBytes(keyPath), 0x10, 0x10 + 32);

                // Repack the new data with the original header and the key.
                byte[] finalSaveData = Ps4SaveUtil.repack(originalPs4Data, modifiedGffData, hmacKey);
                // Overwrite the original save file with the newly created data.
                Files.write(currentFile.toPath(), finalSaveData, StandardOpenOption.TRUNCATE_EXISTING);

                tempGffFile.delete(); // Clean up the temporary file
            }

            statusLabel.setText("All attributes saved successfully!");
            JOptionPane.showMessageDialog(this, "Changes saved successfully!", "Success", JOptionPane.INFORMATION_MESSAGE);

        } catch (Exception ex) {
            statusLabel.setText("Error: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, "An error occurred while saving:\n" + ex.getMessage(), "Save Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                // Use the system look and feel for a more native appearance
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception e) {
                e.printStackTrace();
            }
            new SaveEditor().setVisible(true);
        });
    }
}
