package de.meinplugin.scanner;

import de.willuhn.jameica.gui.Action;
import de.willuhn.util.ApplicationException;

public class ScannerAction implements Action {

    @Override
    public void handleAction(Object context)
            throws ApplicationException {

        new ScanDialog().open();
    }
}

