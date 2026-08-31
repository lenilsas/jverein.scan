package de.meinplugin.scanner;

import de.willuhn.jameica.plugin.AbstractPlugin;
import de.willuhn.util.ApplicationException;

/**
 * Jameica Scanner Plugin.
 *
 * Scannt Dokumente über die Scanner-Bridge.
 *
 * Der Naps2ScannerService wird genau einmal erzeugt
 * und bleibt während der gesamten Jameica-Laufzeit bestehen.
 */
public class ScannerPlugin extends AbstractPlugin {

    public static final String VERSION = "0.1.0";

    private static ScannerPlugin instance;

    private final Naps2ScannerService scannerService;

    public ScannerPlugin() {

        instance = this;

        scannerService =
                new Naps2ScannerService();

        /*
         * Beim Beenden von Jameica die Scanner-Bridge
         * sauber beenden.
         */
        Runtime.getRuntime().addShutdownHook(
            new Thread(
                () -> scannerService.shutdown(),
                "jameica-scanner-shutdown"
            )
        );
    }

    public static ScannerPlugin getInstance() {

        return instance;
    }

    /**
     * Liefert den zentralen Scanner-Service.
     *
     * Diese Instanz wird während der gesamten
     * Jameica-Laufzeit wiederverwendet.
     */
    public Naps2ScannerService getScannerService() {

        return scannerService;
    }

    @Override
    public void init()
            throws ApplicationException {

        /*
         * Die Scanner-Bridge wird bewusst noch nicht
         * hier gestartet.
         *
         * Sie startet erst beim ersten Zugriff auf
         * getScanners() bzw. scan().
         */
    }

    @Override
    public void install()
            throws ApplicationException {
    }

    @Override
    public void uninstall(
            boolean deleteUserData)
            throws ApplicationException {

        /*
         * Scanner-Dokumente werden bewusst
         * nicht automatisch gelöscht.
         */
    }
}