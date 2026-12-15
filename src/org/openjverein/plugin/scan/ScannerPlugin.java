package org.openjverein.plugin.scan;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import de.jost_net.JVerein.gui.parts.BelegPart;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.gui.extension.ExtensionRegistry;
import de.willuhn.jameica.plugin.AbstractPlugin;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;

/**
 * Jameica Scanner Plugin.
 *
 * Scannt Dokumente über die Scanner-Bridge.
 *
 * Der Naps2ScannerService wird genau einmal erzeugt und bleibt während der
 * gesamten Jameica-Laufzeit bestehen.
 */
public class ScannerPlugin extends AbstractPlugin
{
  private static ScannerPlugin instance;

  private final Naps2ScannerService scannerService;

  private List<ScannerDevice> scanners;

  private Settings settings;

  public ScannerPlugin()
  {
    instance = this;

    scannerService = new Naps2ScannerService();

    Thread thread = new Thread(() -> {
      try
      {
        scanners = Collections.unmodifiableList(scannerService.getScanners());
      }
      catch (IOException e)
      {
        GUI.getStatusBar().setErrorText(e.getMessage());
        Logger.error("Fehler beim Suchen der Scaner", e);
      }
    });
    thread.setDaemon(true);
    thread.start();

    // Beim Beenden von Jameica die Scanner-Bridge sauber beenden.
    Runtime.getRuntime().addShutdownHook(new Thread(
        () -> scannerService.shutdown(), "jameica-scanner-shutdown"));

    // Button in BelegPart hinzufügen
    ExtensionRegistry.register((extendable) -> {
      BelegPart part = ((BelegPart) extendable);
      // part.addButton("Scannen", new ScannerAction(), "scanner.png");
    }, "de.jost_net.JVerein.gui.parts.BelegPart");
  }

  public static ScannerPlugin getInstance()
  {
    return instance;
  }

  /**
   * Liefert den zentralen Scanner-Service. Diese Instanz wird während der
   * gesamten Jameica-Laufzeit wiederverwendet.
   */
  public Naps2ScannerService getScannerService()
  {
    return scannerService;
  }

  public List<ScannerDevice> getScanners()
  {
    return scanners;
  }

  public Settings getSettings()
  {
    if (settings == null)
    {
      settings = new Settings(this.getClass());
    }
    return settings;
  }
}
