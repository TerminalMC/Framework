import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A simple script to partially automate incrementing version immediately prior to a release.
 * <p>
 * Could just as well be made a Gradle script, but that generally takes a few extra seconds to
 * execute, and has to use the command-line anyway (UI doesn't work otherwise).
 * <p>
 * It's also practically quite safe to assume that Java is available on the system, and if desired,
 * a Gradle task can use {@link ProcessBuilder} to wrap this.
 * <p>
 * <b>Note:</b> this file is designed to be executed from the project root directory.
 */
class Reversion {
    
    public static void main(String[] args) throws Exception {
        try {
            File changelogFile = new File("CHANGELOG.md");
            if (!changelogFile.isFile()) {
                throw new IllegalArgumentException("Could not find changelog file: "
                                                   + changelogFile.getAbsolutePath());
            }
            System.out.println("Preparing reversion on file: " + changelogFile.getAbsolutePath());
            Path changelogPath = changelogFile.toPath().toAbsolutePath();
            
            String lastVersion = "";
            int lastMajor = 0;
            int lastMc = 1;
            int lastMinor = 0;
            String lastPre = "none";
            int lastBuild = 1;
            
            //
            // Read changelog to get the last version
            //
            List<String> lines = Files.readAllLines(changelogPath);
            Iterator<String> iterator = lines.iterator();
            int lineNumber = 0;
            
            while (iterator.hasNext()) {
                String line = iterator.next();
                if (line.startsWith("##")) {
                    if (!line.equals("## Unreleased")) {
                        throw new IllegalArgumentException(
                            "First H2 in changelog must be 'Unreleased'");
                    }
                    break;
                }
                lineNumber++;
            }
            int unreleasedLineNumber = lineNumber;
            
            Pattern pattern = Pattern.compile(
                "## ((0|[1-9]\\d*)\\.(0|[1-9]\\d*)\\.(0|[1-9]\\d*)(?:-(alpha|beta|pre|rc)\\.(0|[1-9]\\d*))?) \\[\\d{4}-\\d{2}-\\d{2}]");
            boolean hasSeenChangelist = false;
            while (iterator.hasNext()) {
                String line = iterator.next();
                if (line.startsWith("- "))
                    hasSeenChangelist = true;
                if (line.startsWith("##")) {
                    Matcher matcher = pattern.matcher(line);
                    if (!matcher.matches()) {
                        throw new IllegalArgumentException(
                            "Second H2 in changelog must be a version and date of the form '<major>.<minecraft>.<minor>[-<pre>.<build>] \\[yyyy-MM-dd\\]'");
                    }
                    if (!hasSeenChangelist) {
                        throw new IllegalArgumentException(
                            "Changelist must be present between first and second H2 for a valid release");
                    }
                    
                    lastVersion = matcher.group(1);
                    lastMajor = Integer.parseInt(matcher.group(2));
                    lastMc = Integer.parseInt(matcher.group(3));
                    lastMinor = Integer.parseInt(matcher.group(4));
                    if (matcher.group(5) != null) {
                        lastPre = matcher.group(5);
                        lastBuild = Integer.parseInt(matcher.group(6));
                    }
                    break;
                }
            }
            
            //
            // Create UI components
            //
            JSpinner majorSpinner = new JSpinner(
                new SpinnerNumberModel(lastMajor, 0, Integer.MAX_VALUE, 1)
            );
            JSpinner mcSpinner = new JSpinner(
                new SpinnerNumberModel(lastMc, 0, Integer.MAX_VALUE, 1)
            );
            JSpinner minorSpinner = new JSpinner(
                new SpinnerNumberModel(lastMinor, 0, Integer.MAX_VALUE, 1)
            );
            JComboBox<String> preComboBox = new JComboBox<>(new String[]{
                "none",
                "alpha",
                "beta",
                "pre",
                "rc"
            });
            preComboBox.setSelectedItem(lastPre);
            JSpinner buildSpinner = new JSpinner(
                new SpinnerNumberModel(lastBuild, 1, Integer.MAX_VALUE, 1)
            );
            JLabel lastPreview = new JLabel(lastVersion);
            JLabel currentPreview = new JLabel();
            
            //
            // Set up interactions
            //
            Runnable updatePreview = () -> {
                String version = majorSpinner.getValue()
                                 + "."
                                 + mcSpinner.getValue()
                                 + "."
                                 + minorSpinner.getValue();
                if (!"none".equals(preComboBox.getSelectedItem())) {
                    version += "-" + preComboBox.getSelectedItem();
                }
                currentPreview.setText(version);
            };
            majorSpinner.addChangeListener((e) -> {
                minorSpinner.setValue(0);
                buildSpinner.setValue(0);
                updatePreview.run();
            });
            mcSpinner.addChangeListener((e) -> {
                minorSpinner.setValue(0);
                buildSpinner.setValue(0);
                updatePreview.run();
            });
            minorSpinner.addChangeListener((e) -> {
                updatePreview.run();
            });
            preComboBox.addActionListener((e) -> {
                if ("none".equals(preComboBox.getSelectedItem())) {
                    buildSpinner.setEnabled(false);
                }
                else {
                    buildSpinner.setEnabled(true);
                    buildSpinner.setValue(0);
                }
                updatePreview.run();
            });
            buildSpinner.addChangeListener((e) -> {
                updatePreview.run();
            });
            preComboBox.getActionListeners()[0].actionPerformed(null);
            
            //
            // Assemble UI
            //
            JPanel panel = new JPanel(new GridLayout(8, 1));
            ((JSpinner.DefaultEditor) majorSpinner.getEditor()).getTextField().setColumns(1);
            JPanel major = new JPanel(new BorderLayout(3, 0));
            JLabel majorLabel = new JLabel("Major:");
            majorLabel.setPreferredSize(new Dimension(50, 20));
            major.add(majorLabel, BorderLayout.WEST);
            major.add(majorSpinner, BorderLayout.CENTER);
            panel.add(major);
            ((JSpinner.DefaultEditor) mcSpinner.getEditor()).getTextField().setColumns(1);
            JPanel mc = new JPanel(new BorderLayout(3, 0));
            JLabel mcLabel = new JLabel("MC:");
            mcLabel.setPreferredSize(new Dimension(50, 20));
            mc.add(mcLabel, BorderLayout.WEST);
            mc.add(mcSpinner, BorderLayout.CENTER);
            panel.add(mc);
            ((JSpinner.DefaultEditor) minorSpinner.getEditor()).getTextField().setColumns(1);
            JPanel minor = new JPanel(new BorderLayout(3, 0));
            JLabel minorLabel = new JLabel("Minor:");
            minorLabel.setPreferredSize(new Dimension(50, 20));
            minor.add(minorLabel, BorderLayout.WEST);
            minor.add(minorSpinner, BorderLayout.CENTER);
            panel.add(minor);
            JPanel pre = new JPanel(new BorderLayout(3, 0));
            JLabel preLabel = new JLabel("Pre:");
            preLabel.setPreferredSize(new Dimension(50, 20));
            pre.add(preLabel, BorderLayout.WEST);
            pre.add(preComboBox, BorderLayout.CENTER);
            panel.add(pre);
            ((JSpinner.DefaultEditor) buildSpinner.getEditor()).getTextField().setColumns(1);
            JPanel build = new JPanel(new BorderLayout(3, 0));
            JLabel buildLabel = new JLabel("Build:");
            buildLabel.setPreferredSize(new Dimension(50, 20));
            build.add(buildLabel, BorderLayout.WEST);
            build.add(buildSpinner, BorderLayout.CENTER);
            panel.add(build);
            JPanel last = new JPanel(new BorderLayout(3, 0));
            JLabel lastLabel = new JLabel("Last:");
            lastLabel.setPreferredSize(new Dimension(50, 20));
            last.add(lastLabel, BorderLayout.WEST);
            last.add(lastPreview, BorderLayout.CENTER);
            panel.add(last);
            JPanel current = new JPanel(new BorderLayout(3, 0));
            JLabel currentLabel = new JLabel("Current:");
            currentLabel.setPreferredSize(new Dimension(50, 20));
            current.add(currentLabel, BorderLayout.WEST);
            current.add(currentPreview, BorderLayout.CENTER);
            panel.add(current);
            JButton confirmButton = new JButton("Confirm");
            panel.add(confirmButton, BorderLayout.CENTER);
            
            //
            // Pack and show UI
            //
            JFrame frame = new JFrame("Reversion");
            frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            frame.setContentPane(panel);
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            updatePreview.run();
            
            //
            // Setup confirm callback
            //
            confirmButton.addActionListener((e) -> {
                String version = currentPreview.getText();
                String date = LocalDate.now(ZoneId.of("UTC"))
                                       .format(DateTimeFormatter.ISO_LOCAL_DATE);
                String header = "## " + version + " [" + date + "]";
                
                lines.add(unreleasedLineNumber + 1, header);
                lines.add(unreleasedLineNumber + 1, "");
                
                try {
                    Files.write(changelogPath, lines);
                    
                    List<String[]> commands = List.of(
                        new String[]{
                            "git",
                            "add",
                            changelogPath.toString()
                        },
                        new String[]{
                            "git",
                            "commit",
                            "-m",
                            "\"Release " + version + "\""
                        }
                    );
                    
                    for (String[] command : commands) {
                        System.out.println("Executing command: " + Arrays.toString(command));
                        Process process = new ProcessBuilder().command(command).inheritIO().start();
                        process.waitFor();
                    }
                } catch (IOException ex) {
                    System.err.println("Failed to write modified changelog to file:");
                    ex.printStackTrace();
                } catch (InterruptedException ex) {
                    System.err.println("Interrupted while waiting for process to complete");
                    Thread.currentThread().interrupt();
                }
                frame.dispose();
            });
        } catch (Throwable ex) {
            System.err.println("Unexpected error while executing Reversion#main:");
            ex.printStackTrace();
            throw ex;
        }
    }
}
