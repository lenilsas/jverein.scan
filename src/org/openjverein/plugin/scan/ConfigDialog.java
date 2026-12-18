
package org.openjverein.plugin.scan;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.widgets.Composite;

import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.Container;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.BackgroundTask;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class ConfigDialog extends AbstractDialog<Void>
{
  private static final String PREFIX = "scanner.";

  private SelectInput scannerInput;

  private SelectInput sourceInput;

  private SelectInput dpiInput;

  private SelectInput colorInput;

  private final ScannerPlugin plugin;

  private final Settings settings;

  private final List<ScannerDevice> scanners;

  public ConfigDialog() throws ApplicationException, IOException
  {
    super(POSITION_CENTER, true);

    plugin = ScannerPlugin.getInstance();

    if (plugin == null)
    {
      throw new IllegalStateException(
          "ScannerPlugin ist noch nicht initialisiert.");
    }

    settings = plugin.getSettings();
    scanners = plugin.getScannerService().getScanners();

    setTitle("Scanner-Einstellungen");
    setSize(600, 350);
  }

  @Override
  protected void paint(Composite parent)
  {
    Container container = new SimpleContainer(parent);

    container.addText("Scanner-Einstellungen", false);

    scannerInput = new SelectInput(scanners, null);
    scannerInput.addListener(e -> updateScannerCapabilities());
    container.addLabelPair("Scanner:", scannerInput);

    sourceInput = new SelectInput(new ArrayList<String>(), null);
    container.addLabelPair("Quelle:", sourceInput);

    dpiInput = new SelectInput(List.of("150", "200", "300", "400", "600"),
        "300");
    container.addLabelPair("Auflösung:", dpiInput);

    colorInput = new SelectInput(new ArrayList<String>(), null);
    container.addLabelPair("Farbe:", colorInput);

    ButtonArea buttons = new ButtonArea();

    buttons.addButton("Scanner suchen", c -> loadScanners(), null, false,
        "view-refresh.png");

    buttons.addButton("Speichern", c -> saveSettings(), null, true,
        "document-save.png");

    buttons.addButton("Abbrechen", c -> {
      throw new OperationCanceledException();
    }, null, false, "process-stop.png");

    container.addButtonArea(buttons);

    loadSettings();
  }

  private void loadSettings()
  {
    String scannerId = settings.getString(PREFIX + "id", null);

    if (scannerId != null && scanners != null)
    {
      for (ScannerDevice scanner : scanners)
      {
        if (scanner.getId().equals(scannerId))
        {
          scannerInput.setValue(scanner);
          updateScannerCapabilities();
          break;
        }
      }
    }

    if (scannerInput.getValue() == null && scanners != null
        && !scanners.isEmpty())
    {
      scannerInput.setValue(scanners.get(0));
      updateScannerCapabilities();
    }

    dpiInput.setValue(String.valueOf(settings.getInt(PREFIX + "dpi", 300)));
  }

  private void updateScannerCapabilities()
  {
    ScannerDevice scanner = (ScannerDevice) scannerInput.getValue();

    if (scanner == null)
      return;

    List<String> sources = new ArrayList<>();

    if (scanner.supportsFlatbed())
      sources.add("Glas");

    if (scanner.supportsFeeder())
      sources.add("Einzug (ADF)");

    if (scanner.supportsDuplex())
      sources.add("Duplex (ADF)");

    sourceInput.setList(sources);

    List<String> colors = new ArrayList<>();

    if (scanner.supportsColor())
      colors.add("Farbe");

    if (scanner.supportsGrayscale())
      colors.add("Graustufen");

    if (scanner.supportsBlackAndWhite())
      colors.add("Schwarzweiß");

    colorInput.setList(colors);

    String savedSource = settings.getString(PREFIX + "source", null);

    String savedColor = settings.getString(PREFIX + "color", null);

    if (sources.contains(savedSource))
      sourceInput.setValue(savedSource);
    else if (!sources.isEmpty())
      sourceInput.setValue(sources.get(0));

    if (colors.contains(savedColor))
      colorInput.setValue(savedColor);
    else if (!colors.isEmpty())
      colorInput.setValue(colors.get(0));
  }

  private void saveSettings()
  {
    ScannerDevice scanner = (ScannerDevice) scannerInput.getValue();

    String source = (String) sourceInput.getValue();
    String color = (String) colorInput.getValue();
    String dpi = (String) dpiInput.getValue();

    if (scanner == null || source == null || color == null || dpi == null)
    {
      GUI.getStatusBar().setErrorText("Bitte alle Einstellungen auswählen.");
      return;
    }

    settings.setAttribute(PREFIX + "id", scanner.getId());
    settings.setAttribute(PREFIX + "source", source);
    settings.setAttribute(PREFIX + "color", color);
    settings.setAttribute(PREFIX + "dpi", Integer.parseInt(dpi));

    close();
  }

  @Override
  protected Void getData()
  {
    return null;
  }

  private boolean searching = false;

  private void loadScanners()
  {
    if (searching)
      return;

    searching = true;

    BackgroundTask task = new BackgroundTask()
    {
      @Override
      public void run(ProgressMonitor monitor) throws ApplicationException
      {
        try
        {
          monitor.log("Suche Scanner...");
          List<ScannerDevice> found = plugin.getScannerService()
              .discoverScanners();

          getDisplay().asyncExec(() -> {
            if (getShell() == null || getShell().isDisposed())
              return;

            searching = false;

            scannerInput.setList(found);

            if (found.isEmpty())
            {
              monitor.setStatus(ProgressMonitor.STATUS_ERROR);
              monitor.setStatusText("Es wurden keine Scanner gefunden.");
              monitor.setPercentComplete(100);
              return;
            }

            String savedId = settings.getString(PREFIX + "id", null);

            ScannerDevice selected = found.stream()
                .filter(s -> s.getId().equals(savedId)).findFirst()
                .orElse(found.get(0));

            scannerInput.setValue(selected);
            updateScannerCapabilities();

            monitor.setStatus(ProgressMonitor.STATUS_DONE);
            monitor.setStatusText(found.size() + " Scanner gefunden.");
            monitor.setPercentComplete(100);
          });
        }
        catch (IOException e)
        {
          monitor.setStatus(ProgressMonitor.STATUS_ERROR);
          monitor.setStatusText(
              "Fehler bei der Scannererkennung: " + e.getMessage());
          monitor.setPercentComplete(100);
        }
      }

      @Override
      public boolean isInterrupted()
      {
        return false;
      }

      @Override
      public void interrupt()
      {
      }
    };
    Application.getController().start(task);
  }
}
