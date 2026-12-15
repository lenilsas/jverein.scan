package org.openjverein.plugin.scan;

import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class ScannerConfigAction implements Action
{

  @Override
  public void handleAction(Object context) throws ApplicationException
  {
    try
    {
      new ConfigDialog().open();
    }
    catch (OperationCanceledException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      GUI.getStatusBar().setErrorText(e.getMessage());
      Logger.error("Fehler beim Öffnen des Dialogs", e);
    }
  }

}
