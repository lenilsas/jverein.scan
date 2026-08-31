package de.meinplugin.scanner;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class Naps2ScannerService {

    private Process runningProcess;

    /**
     * Ermittelt die unter dem aktuellen Betriebssystem
     * verfügbaren NAPS2-Aufrufe.
     */
    private List<List<String>> getNaps2Commands() {

        List<List<String>> commands = new ArrayList<>();

        String os =
                System.getProperty("os.name")
                        .toLowerCase();

        if (os.contains("win")) {

            commands.add(
                list(
                    "NAPS2.Console.exe"
                )
            );

            commands.add(
                list(
                    "C:\\Program Files\\NAPS2\\NAPS2.Console.exe"
                )
            );

            commands.add(
                list(
                    "C:\\Program Files (x86)\\NAPS2\\NAPS2.Console.exe"
                )
            );

        } else if (os.contains("mac")) {

            commands.add(
                list(
                    "/Applications/NAPS2.app/Contents/MacOS/NAPS2",
                    "console"
                )
            );

            commands.add(
                list(
                    "naps2",
                    "console"
                )
            );

        } else {

            commands.add(
                list(
                    "naps2",
                    "console"
                )
            );

            commands.add(
                list(
                    "flatpak",
                    "run",
                    "com.naps2.Naps2",
                    "console"
                )
            );
        }

        return commands;
    }

    private static List<String> list(String... values) {
        List<String> result = new ArrayList<>();

        for (String value : values) {
            result.add(value);
        }

        return result;
    }

    /**
     * Sucht einen funktionierenden NAPS2-Aufruf.
     */
    private List<String> findNaps2()
            throws IOException {

        for (List<String> command :
                getNaps2Commands()) {

            try {

                List<String> test =
                        new ArrayList<>(command);

                test.add("--help");

                ProcessBuilder pb =
                        new ProcessBuilder(test);

                pb.redirectErrorStream(true);

                Process process = pb.start();

                process.waitFor();

                if (process.exitValue() == 0) {
                    return command;
                }

            } catch (Exception ignored) {
                // nächsten Kandidaten probieren
            }
        }

        throw new IOException(
                "NAPS2 wurde nicht gefunden. " +
                "Bitte installieren Sie NAPS2."
        );
    }

    /**
     * Liefert alle Scanner.
     */
    public List<ScannerDevice> getScanners()
            throws Exception {

        List<String> base =
                findNaps2();

        Set<ScannerDevice> result =
                new LinkedHashSet<>();

        for (String driver : getDrivers()) {

            List<String> command =
                    new ArrayList<>(base);

            command.add(
                    "--listdevices"
            );

            command.add(
                    "--driver"
            );

            command.add(driver);

            ProcessBuilder pb =
                    new ProcessBuilder(command);

            pb.redirectErrorStream(true);

            Process process = pb.start();

            try (
                BufferedReader reader =
                    new BufferedReader(
                        new InputStreamReader(
                            process.getInputStream(),
                            StandardCharsets.UTF_8
                        )
                    )
            ) {

                String line;

                while (
                    (line = reader.readLine()) != null
                ) {

                    line = line.trim();

                    if (!line.isEmpty()) {

                        result.add(
                            new ScannerDevice(
                                line,
                                driver
                            )
                        );
                    }
                }
            }

            process.waitFor();
        }

        return new ArrayList<>(result);
    }

    private List<String> getDrivers() {

        String os =
                System.getProperty("os.name")
                        .toLowerCase();

        List<String> result =
                new ArrayList<>();

        if (os.contains("win")) {

            result.add("wia");
            result.add("twain");
            result.add("escl");

        } else if (os.contains("mac")) {

            result.add("apple");
            result.add("twain");
            result.add("escl");

        } else {

            result.add("sane");
            result.add("escl");
        }

        return result;
    }

    /**
     * Führt einen Scan durch.
     */
    public Path scan(
            ScannerDevice scanner,
            ScanOptions options,
            Path output)
            throws Exception {

        Files.createDirectories(
                output.getParent()
        );

        List<String> command =
                new ArrayList<>(
                    findNaps2()
                );

        command.add("-o");
        command.add(
                output.toAbsolutePath().toString()
        );

        command.add("--noprofile");

        command.add("--driver");
        command.add(scanner.getDriver());

        command.add("--device");
        command.add(scanner.getName());

        command.add("--source");
        command.add(
                source(options.getSource())
        );

        command.add("--pagesize");
        command.add(
                options.getPageSize()
        );

        command.add("--dpi");
        command.add(
                Integer.toString(
                    options.getDpi()
                )
        );

        command.add("--bitdepth");
        command.add(
                bitDepth(
                    options.getBitDepth()
                )
        );

        if (options.isDeskew()) {
            command.add("--deskew");
        }

        if (options.isOcr()) {

            command.add("--ocrlang");
            command.add(
                    options.getOcrLanguage()
            );
        }

        command.add("--force");

        command.add("--verbose");

        ProcessBuilder pb =
                new ProcessBuilder(command);

        pb.redirectErrorStream(true);

        synchronized (this) {
            runningProcess = pb.start();
        }

        StringBuilder log =
                new StringBuilder();

        try (
            BufferedReader reader =
                new BufferedReader(
                    new InputStreamReader(
                        runningProcess.getInputStream(),
                        StandardCharsets.UTF_8
                    )
                )
        ) {

            String line;

            while (
                (line = reader.readLine()) != null
            ) {

                log.append(line)
                    .append('\n');
            }
        }

        int exitCode =
                runningProcess.waitFor();

        synchronized (this) {
            runningProcess = null;
        }

        if (exitCode != 0) {

            throw new IOException(
                "NAPS2 konnte den Scan nicht durchführen.\n\n"
                + log
            );
        }

        if (!Files.exists(output)) {

            throw new IOException(
                "NAPS2 wurde beendet, aber keine "
                + "PDF-Datei erzeugt.\n\n"
                + log
            );
        }

        return output;
    }

    /**
     * Bricht einen laufenden Scan ab.
     */
    public synchronized void cancel() {

        if (runningProcess != null) {

            runningProcess.destroy();

            runningProcess = null;
        }
    }

    private String source(
            ScanOptions.Source source) {

        switch (source) {

            case GLASS:
                return "glass";

            case DUPLEX:
                return "duplex";

            case FEEDER:
            default:
                return "feeder";
        }
    }

    private String bitDepth(
            ScanOptions.BitDepth depth) {

        switch (depth) {

            case GRAY:
                return "gray";

            case BW:
                return "bw";

            case COLOR:
            default:
                return "color";
        }
    }
}

