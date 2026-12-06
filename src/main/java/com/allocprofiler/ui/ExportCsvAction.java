package com.allocprofiler.ui;

import com.allocprofiler.report.CsvExporter;
import com.allocprofiler.report.ProfilerSnapshot;
import com.allocprofiler.report.SessionMetadata;
import java.awt.Component;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class ExportCsvAction implements ActionListener
{
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Component parent;
    private final Supplier<ProfilerSnapshot> latest;

    public ExportCsvAction(Component parent, Supplier<ProfilerSnapshot> latest)
    {
        this.parent = parent;
        this.latest = latest;
    }

    @Override
    public void actionPerformed(ActionEvent e)
    {
        // capturingbefore the dialog opens, so the file reflects the moment of the click.
        ProfilerSnapshot snapshot = latest.get();
        LocalDateTime now = LocalDateTime.now();
        if (snapshot == null)
        {
            message("No data yet. Try again in a second.", "Nothing to export", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        Optional<Path> target = chooseFile(now);
        if (target.isEmpty())
        {
            return;
        }
        try
        {
            CsvExporter.write(target.get(), snapshot.plugins(), SessionMetadata.describe(snapshot, now));
        }
        catch (IOException ex)
        {
            message("Could not write file:\n" + ex.getMessage(), "Export failed", JOptionPane.ERROR_MESSAGE);
            return;
        }
        message("Saved " + snapshot.plugins().size() + " rows to\n" + target.get().toAbsolutePath(),
                "Export complete", JOptionPane.INFORMATION_MESSAGE);
    }

    private Optional<Path> chooseFile(LocalDateTime now)
    {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export allocation snapshot");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV files", "csv"));
        chooser.setSelectedFile(new File("allocation-profile-" + now.format(FILE_STAMP) + ".csv"));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION)
        {
            return Optional.empty();
        }
        return Optional.of(withCsvExtension(chooser.getSelectedFile().toPath()));
    }

    private static Path withCsvExtension(Path file)
    {
        String name = file.getFileName().toString();
        return name.toLowerCase(Locale.ROOT).endsWith(".csv") ? file : file.resolveSibling(name + ".csv");
    }

    private void message(String text, String title, int type)
    {
        JOptionPane.showMessageDialog(parent, text, title, type);
    }
}
