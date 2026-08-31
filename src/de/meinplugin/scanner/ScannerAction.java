package de.meinplugin.scanner;

import de.willuhn.jameica.gui.Action;

public class ScannerAction implements Action {

    @Override
    public void handleAction(Object context) {

        ScanDialog dialog =
                new ScanDialog();

        dialog.open();
    }
}