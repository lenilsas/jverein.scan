package de.meinplugin.scanner;

import de.willuhn.jameica.plugin.AbstractPlugin;
import de.willuhn.util.ApplicationException;

/**
 * Jameica Scanner Plugin.
 *
 * Scannt Dokumente über die Open-Source-Anwendung NAPS2.
 */
public class ScannerPlugin extends AbstractPlugin {

    public static final String VERSION = "0.1.0";

    private static ScannerPlugin instance;

    public ScannerPlugin() {
        instance = this;
    }

    public static ScannerPlugin getInstance() {
        return instance;
    }

    @Override
    public void init() throws ApplicationException {
        // Keine Initialisierung erforderlich.
    }

    @Override
    public void install() throws ApplicationException {
        // Keine Installation erforderlich.
    }

    @Override
    public void uninstall(boolean deleteUserData)
            throws ApplicationException {
        // Scanner-Dokumente werden bewusst nicht automatisch gelöscht.
    }
}

