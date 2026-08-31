package de.meinplugin.scanner;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

public class ScanDialog {

    private Shell shell;

    private Combo scannerCombo;
    private Combo sourceCombo;
    private Combo dpiCombo;
    private Combo colorCombo;

    private Button deskew;
    private Button ocr;

    private Button scanButton;
    private Button cancelButton;

    private ProgressBar progress;

    private Text status;

    private final Naps2ScannerService service =
            new Naps2ScannerService();

    private List<ScannerDevice> scanners;

    public void open() {

        Display display =
                Display.getDefault();

        shell =
                new Shell(
                    display,
                    SWT.DIALOG_TRIM
                    | SWT.APPLICATION_MODAL
                );

        shell.setText(
                "Dokument scannen"
        );

        shell.setSize(
                600,
                500
        );

        GridLayout layout =
                new GridLayout(
                    2,
                    false
                );

        layout.marginWidth = 15;
        layout.marginHeight = 15;

        shell.setLayout(layout);

        createControls();

        shell.open();

        loadScanners();

        while (!shell.isDisposed()) {

            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
    }

    private void createControls() {

        Label scannerLabel =
                new Label(shell, SWT.NONE);

        scannerLabel.setText(
                "Scanner:"
        );

        scannerCombo =
                new Combo(
                    shell,
                    SWT.READ_ONLY
                );

        scannerCombo.setLayoutData(
                new GridData(
                    SWT.FILL,
                    SWT.CENTER,
                    true,
                    false
                )
        );

        Label sourceLabel =
                new Label(shell, SWT.NONE);

        sourceLabel.setText(
                "Quelle:"
        );

        sourceCombo =
                new Combo(
                    shell,
                    SWT.READ_ONLY
                );

        sourceCombo.setItems(
                "Glas",
                "Einzug (ADF)",
                "Duplex (ADF)"
        );

        sourceCombo.select(1);

        sourceCombo.setLayoutData(
                new GridData(
                    SWT.FILL,
                    SWT.CENTER,
                    true,
                    false
                )
        );

        Label dpiLabel =
                new Label(shell, SWT.NONE);

        dpiLabel.setText(
                "Auflösung:"
        );

        dpiCombo =
                new Combo(
                    shell,
                    SWT.READ_ONLY
                );

        dpiCombo.setItems(
                "150",
                "200",
                "300",
                "400",
                "600"
        );

        dpiCombo.select(2);

        dpiCombo.setLayoutData(
                new GridData(
                    SWT.FILL,
                    SWT.CENTER,
                    true,
                    false
                )
        );

        Label colorLabel =
                new Label(shell, SWT.NONE);

        colorLabel.setText(
                "Farbe:"
        );

        colorCombo =
                new Combo(
                    shell,
                    SWT.READ_ONLY
                );

        colorCombo.setItems(
                "Farbe",
                "Graustufen",
                "Schwarzweiß"
        );

        colorCombo.select(0);

        colorCombo.setLayoutData(
                new GridData(
                    SWT.FILL,
                    SWT.CENTER,
                    true,
                    false
                )
        );

        Label empty =
                new Label(shell, SWT.NONE);

        empty.setText("");

        deskew =
                new Button(
                    shell,
                    SWT.CHECK
                );

        deskew.setText(
                "Seiten automatisch begradigen"
        );

        deskew.setSelection(true);

        deskew.setLayoutData(
                new GridData(
                    SWT.LEFT,
                    SWT.CENTER,
                    false,
                    false,
                    2,
                    1
                )
        );

        ocr =
                new Button(
                    shell,
                    SWT.CHECK
                );

        ocr.setText(
                "OCR durchführen (Deutsch)"
        );

        ocr.setSelection(true);

        ocr.setLayoutData(
                new GridData(
                    SWT.LEFT,
                    SWT.CENTER,
                    false,
                    false,
                    2,
                    1
                )
        );

        status =
                new Text(
                    shell,
                    SWT.MULTI
                    | SWT.READ_ONLY
                    | SWT.WRAP
                    | SWT.BORDER
                );

        status.setText(
                "Scanner werden gesucht ..."
        );

        status.setLayoutData(
                new GridData(
                    SWT.FILL,
                    SWT.FILL,
                    true,
                    true,
                    2,
                    1
                )
        );

        progress =
                new ProgressBar(
                    shell,
                    SWT.INDETERMINATE
                );

        progress.setVisible(false);

        progress.setLayoutData(
                new GridData(
                    SWT.FILL,
                    SWT.CENTER,
                    true,
                    false,
                    2,
                    1
                )
        );

        scanButton =
                new Button(
                    shell,
                    SWT.PUSH
                );

        scanButton.setText(
                "Scannen"
        );

        scanButton.setEnabled(false);

        scanButton.addListener(
            SWT.Selection,
            event -> startScan()
        );

        cancelButton =
                new Button(
                    shell,
                    SWT.PUSH
                );

        cancelButton.setText(
                "Abbrechen"
        );

        cancelButton.addListener(
            SWT.Selection,
            event -> {

                service.cancel();

                shell.close();
            }
        );

        scanButton.setLayoutData(
                new GridData(
                    SWT.RIGHT,
                    SWT.CENTER,
                    true,
                    false
                )
        );

        cancelButton.setLayoutData(
                new GridData(
                    SWT.LEFT,
                    SWT.CENTER,
                    false,
                    false
                )
        );
    }

    private void loadScanners() {

        Thread thread =
                new Thread(
                    () -> {

                        try {

                            List<ScannerDevice> found =
                                    service.getScanners();

                            Display.getDefault()
                                    .asyncExec(
                                        () -> {

                                            if (shell.isDisposed()) {
                                                return;
                                            }

                                            scanners = found;

                                            scannerCombo.removeAll();

                                            for (
                                                ScannerDevice scanner :
                                                scanners
                                            ) {

                                                scannerCombo.add(
                                                        scanner.toString()
                                                );
                                            }

                                            if (!scanners.isEmpty()) {

                                                scannerCombo.select(0);

                                                scanButton.setEnabled(true);

                                                setStatus(
                                                    scanners.size()
                                                    + " Scanner gefunden."
                                                );

                                            } else {

                                                setStatus(
                                                    "Kein Scanner gefunden."
                                                    + "\n\n"
                                                    + "Bitte prüfen Sie, ob "
                                                    + "der Scanner angeschlossen "
                                                    + "und NAPS2 installiert ist."
                                                );
                                            }
                                        }
                                    );

                        } catch (Exception e) {

                            Display.getDefault()
                                    .asyncExec(
                                        () -> {

                                            if (!shell.isDisposed()) {

                                                setStatus(
                                                    "Fehler beim Erkennen "
                                                    + "der Scanner:\n\n"
                                                    + e.getMessage()
                                                );
                                            }
                                        }
                                    );
                        }
                    },
                    "jameica-scanner-discovery"
                );

        thread.setDaemon(true);
        thread.start();
    }

    private void startScan() {

        if (
            scanners == null
            || scanners.isEmpty()
            || scannerCombo.getSelectionIndex() < 0
        ) {
            return;
        }

        ScannerDevice scanner =
                scanners.get(
                    scannerCombo.getSelectionIndex()
                );

        ScanOptions options =
                new ScanOptions();

        switch (
            sourceCombo.getSelectionIndex()
        ) {

            case 0:
                options.setSource(
                    ScanOptions.Source.GLASS
                );
                break;

            case 2:
                options.setSource(
                    ScanOptions.Source.DUPLEX
                );
                break;

            default:
                options.setSource(
                    ScanOptions.Source.FEEDER
                );
                break;
        }

        options.setDpi(
            Integer.parseInt(
                dpiCombo.getText()
            )
        );

        switch (
            colorCombo.getSelectionIndex()
        ) {

            case 1:
                options.setBitDepth(
                    ScanOptions.BitDepth.GRAY
                );
                break;

            case 2:
                options.setBitDepth(
                    ScanOptions.BitDepth.BW
                );
                break;

            default:
                options.setBitDepth(
                    ScanOptions.BitDepth.COLOR
                );
        }

        options.setDeskew(
                deskew.getSelection()
        );

        options.setOcr(
                ocr.getSelection()
        );

        Path output =
                createOutputFile();

        scanButton.setEnabled(false);

        progress.setVisible(true);

        setStatus(
                "Scan läuft ...\n"
                + "Bitte warten."
        );

        Thread thread =
                new Thread(
                    () -> {

                        try {

                            Path result =
                                    service.scan(
                                        scanner,
                                        options,
                                        output
                                    );

                            Display.getDefault()
                                    .asyncExec(
                                        () -> {

                                            if (shell.isDisposed()) {
                                                return;
                                            }

                                            progress.setVisible(false);

                                            setStatus(
                                                "Scan erfolgreich.\n\n"
                                                + result
                                            );

                                            scanButton.setEnabled(true);
                                        }
                                    );

                        } catch (Exception e) {

                            Display.getDefault()
                                    .asyncExec(
                                        () -> {

                                            if (shell.isDisposed()) {
                                                return;
                                            }

                                            progress.setVisible(false);

                                            setStatus(
                                                "Scan fehlgeschlagen:\n\n"
                                                + e.getMessage()
                                            );

                                            scanButton.setEnabled(true);
                                        }
                                    );
                        }
                    },
                    "jameica-scanner-scan"
                );

        thread.setDaemon(true);
        thread.start();
    }

    private Path createOutputFile() {

        String date =
                new SimpleDateFormat(
                    "yyyy-MM-dd_HH-mm-ss"
                ).format(
                    new Date()
                );

        Path directory =
                Paths.get(
                    System.getProperty("user.home"),
                    ".jameica",
                    "scanner",
                    "documents"
                );

        try {
            Files.createDirectories(directory);
        } catch (Exception e) {
            throw new RuntimeException(
                "Dokumentenverzeichnis konnte nicht "
                + "angelegt werden.",
                e
            );
        }

        return directory.resolve(
                "scan-" + date + ".pdf"
        );
    }

    private void setStatus(String text) {

        if (!status.isDisposed()) {
            status.setText(text);
        }
    }
}

