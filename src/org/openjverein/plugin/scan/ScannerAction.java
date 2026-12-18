
package org.openjverein.plugin.scan;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.Date;

import de.jost_net.JVerein.gui.parts.BelegPart;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.BackgroundTask;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class ScannerAction implements Action
{
  private static final String PREFIX = "scanner.";

  private final BelegPart part;

  public ScannerAction(BelegPart part)
  {
    this.part = part;
  }

  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    ScannerPlugin plugin = ScannerPlugin.getInstance();
    Settings settings = plugin.getSettings();

    String scannerId = settings.getString(PREFIX + "id", null);
    String source = settings.getString(PREFIX + "source", null);
    String color = settings.getString(PREFIX + "color", null);
    int dpi = settings.getInt(PREFIX + "dpi", 300);

    if (scannerId == null || source == null || color == null)
    {
      try
      {
        new ConfigDialog().open();

        scannerId = settings.getString(PREFIX + "id", null);
        source = settings.getString(PREFIX + "source", null);
        color = settings.getString(PREFIX + "color", null);
        dpi = settings.getInt(PREFIX + "dpi", 300);
      }
      catch (Exception e)
      {
        Logger.error("Fehler beim öffnen des Scanner-Auswahl Dialogs", e);
      }
    }

    try
    {
      if (plugin.getScannerService().getScanners() == null)
      {
        throw new ApplicationException("Scanner Noch nicht geladen.");
      }

      final String id = scannerId;
      ScannerDevice scanner = plugin.getScannerService().getScanners().stream()
          .filter(s -> s.getId().equals(id)).findFirst().orElse(null);

      if (scanner == null)
      {
        GUI.getStatusBar()
            .setErrorText("Der konfigurierte Scanner wurde nicht gefunden.");
        return;
      }

      ScanOptions options = createScanOptions(source, color, dpi);

      startScan(plugin, scanner, options);
    }
    catch (IOException e)
    {
     Logger.error("Fehler beim lesen der Scanner",e);
     throw new ApplicationException("Fehler beim lesen der Scanner: "+e.getMessage());
    }
  }

  private ScanOptions createScanOptions(String source, String color, int dpi)
  {
    ScanOptions options = new ScanOptions();

    switch (source)
    {
      case "Glas":
        options.setSource(ScanOptions.Source.GLASS);
        break;

      case "Einzug (ADF)":
        options.setSource(ScanOptions.Source.FEEDER);
        break;

      case "Duplex (ADF)":
        options.setSource(ScanOptions.Source.DUPLEX);
        break;

      default:
        throw new IllegalArgumentException("Ungültige Scanquelle: " + source);
    }

    switch (color)
    {
      case "Farbe":
        options.setBitDepth(ScanOptions.BitDepth.COLOR);
        break;

      case "Graustufen":
        options.setBitDepth(ScanOptions.BitDepth.GRAY);
        break;

      case "Schwarzweiß":
        options.setBitDepth(ScanOptions.BitDepth.BW);
        break;

      default:
        throw new IllegalArgumentException("Ungültiger Farbmodus: " + color);
    }

    options.setDpi(dpi);

    return options;
  }

  private void startScan(ScannerPlugin plugin, ScannerDevice scanner,
      ScanOptions options)
  {
    BackgroundTask task = new BackgroundTask()
    {
      private volatile boolean interrupted;

      @Override
      public void run(ProgressMonitor monitor) throws ApplicationException
      {
        Path result = null;

        try
        {
          monitor.setStatusText("Dokument wird gescannt ...");

          String filename = "Scan-"
              + new SimpleDateFormat("yyyy-MM-dd_HH-mm-ss").format(new Date());

          result = Files.createTempFile(filename, ".pdf");

          plugin.getScannerService().scan(scanner, options, result);

          if (interrupted)
          {
            Files.deleteIfExists(result);
            return;
          }

          monitor.setStatusText("Scan erfolgreich.");
          monitor.setStatus(ProgressMonitor.STATUS_DONE);
          monitor.setPercentComplete(100);

          part.addFile(new String[] { result.toString() });
        }
        catch (IOException e)
        {
          if (result != null)
          {
            try
            {
              Files.deleteIfExists(result);
            }
            catch (IOException cleanupError)
            {
              e.addSuppressed(cleanupError);
            }
          }

          throw new ApplicationException(
              "Fehler beim Scannen: " + e.getMessage(), e);
        }
      }

      @Override
      public void interrupt()
      {
        interrupted = true;
      }

      @Override
      public boolean isInterrupted()
      {
        return interrupted;
      }
    };

    Application.getController().start(task);
  }
}
