package de.meinplugin.scanner;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

public class Naps2ScannerService
{

  private final ObjectMapper mapper = new ObjectMapper();

  /*
   * Die Bridge bleibt während der gesamten Lebensdauer dieses Service-Objekts
   * laufen.
   */
  private Process runningProcess;

  private BufferedWriter bridgeWriter;

  private BufferedReader bridgeReader;

  /*
   * Gecachte Scannerliste.
   *
   * null = bisher noch nicht ermittelt.
   */
  private List<ScannerDevice> cachedScanners;

  /**
   * Liefert das Betriebssystem.
   */
  private String getOs()
  {

    return System.getProperty("os.name").toLowerCase();
  }

  /**
   * Liefert das passende .NET-Runtime-Kürzel.
   */
  private String getRuntime()
  {

    String os = getOs();

    if (os.contains("win"))
    {
      return "win-x64";
    }

    if (os.contains("mac"))
    {
      return "osx-x64";
    }

    return "linux-x64";
  }

  /**
   * Ermittelt den Pfad zur Scanner-Bridge.
   */
  private Path findBridge() throws IOException
  {

    String os = System.getProperty("os.name").toLowerCase();

    String runtime = getRuntime();

    String executable = os.contains("win") ? "scanner-bridge.exe"
        : "scanner-bridge";

    /*
     * Speicherort des geladenen Plugin-JARs.
     *
     * Normal:
     *
     * plugins/jameica.scanner/ jameica.scanner.jar
     * scanner/linux-x64/scanner-bridge
     */
    try
    {

      Path jar = Path.of(Naps2ScannerService.class.getProtectionDomain()
          .getCodeSource().getLocation().toURI());

      Path pluginDirectory = Files.isRegularFile(jar) ? jar.getParent() : jar;

      Path bridge = pluginDirectory.resolve("scanner").resolve(runtime)
          .resolve(executable);

      if (Files.isRegularFile(bridge) && Files.isExecutable(bridge))
      {

        return bridge;
      }

      /*
       * Entwicklungsumgebung:
       *
       * target/classes -> ../plugin/scanner/...
       */
      Path developmentBridge = pluginDirectory.resolve("..").resolve("plugin")
          .resolve("scanner").resolve(runtime).resolve(executable).normalize();

      if (Files.isRegularFile(developmentBridge)
          && Files.isExecutable(developmentBridge))
      {

        return developmentBridge;
      }

      throw new IOException("Scanner-Bridge wurde nicht gefunden:\n" + bridge
          + "\n\n" + "Entwicklungs-Pfad geprüft:\n" + developmentBridge + "\n\n"
          + "Erwartete Runtime: " + runtime);

    }
    catch (Exception e)
    {

      if (e instanceof IOException)
      {
        throw (IOException) e;
      }

      throw new IOException(
          "Pfad zur Scanner-Bridge konnte nicht " + "ermittelt werden.", e);
    }
  }

  /**
   * Startet die Bridge genau einmal.
   *
   * Läuft die Bridge bereits, wird der vorhandene Prozess weiterverwendet.
   */
  private synchronized void startBridge() throws IOException
  {

    if (runningProcess != null && runningProcess.isAlive())
    {

      return;
    }

    Path bridge = findBridge();

    ProcessBuilder pb = new ProcessBuilder(bridge.toAbsolutePath().toString());

    /*
     * stdout = ausschließlich JSON stderr = Fehlermeldungen/Debug
     */
    pb.redirectErrorStream(false);

    Process process = pb.start();

    runningProcess = process;

    bridgeWriter = new BufferedWriter(new OutputStreamWriter(
        process.getOutputStream(), StandardCharsets.UTF_8));

    bridgeReader = new BufferedReader(new InputStreamReader(
        process.getInputStream(), StandardCharsets.UTF_8));
  }

  /**
   * Prüft, ob die Bridge noch läuft.
   */
  private synchronized boolean isBridgeRunning()
  {

    return runningProcess != null && runningProcess.isAlive();
  }

  /**
   * Sendet eine Anfrage an die bereits laufende Bridge.
   *
   * Die Bridge wird bei Bedarf einmalig gestartet.
   */
  private synchronized JsonNode send(String json) throws Exception
  {

    /*
     * Bridge nur starten, wenn sie noch nicht läuft.
     */
    startBridge();

    /*
     * Anfrage senden.
     */
    bridgeWriter.write(json);
    bridgeWriter.newLine();
    bridgeWriter.flush();

    /*
     * Genau eine JSON-Antwort lesen.
     */
    String response = bridgeReader.readLine();

    if (response == null)
    {

      /*
       * Bridge ist unerwartet beendet worden.
       */
      cleanupBridge();

      throw new IOException(
          "Scanner-Bridge wurde beendet " + "und hat keine Antwort geliefert.");
    }

    JsonNode result = mapper.readTree(response);

    if (!result.path("Success").asBoolean())
    {

      String error = result.path("Error")
          .asText("Unbekannter Fehler der Scanner-Bridge.");

      throw new IOException(error);
    }

    return result;
  }

  /**
   * Liefert alle Scanner.
   *
   * Die Erkennung wird nur einmal durchgeführt.
   *
   * Bei weiteren Aufrufen wird die gecachte Liste zurückgegeben.
   */
  public synchronized List<ScannerDevice> getScanners() throws Exception
  {

    /*
     * Bereits erkannt?
     */
    if (cachedScanners != null)
    {

      return new ArrayList<>(cachedScanners);
    }

    /*
     * Scanner erstmalig erkennen.
     */
    String request = mapper
        .writeValueAsString(new BridgeRequest("listDevices"));

    JsonNode response = send(request);

    JsonNode data = response.path("Data");

    List<ScannerDevice> result = new ArrayList<>();

    if (data.isArray())
    {

      Iterator<JsonNode> iterator = data.elements();

      while (iterator.hasNext())
      {

        JsonNode device = iterator.next();

        String id = device.path("id").asText();

        String name = device.path("name").asText();

        String driver = device.path("driver").asText();

        if (id.isEmpty())
        {
          continue;
        }

        boolean supportsFlatbed =
            device.path("supportsFlatbed")
            .asBoolean(true);

            boolean supportsFeeder =
            device.path("supportsFeeder")
            .asBoolean(false);

            boolean supportsDuplex =
            device.path("supportsDuplex")
            .asBoolean(false);

            boolean supportsColor =
            device.path("supportsColor")
            .asBoolean(true);

            boolean supportsGrayscale =
            device.path("supportsGrayscale")
            .asBoolean(true);

            boolean supportsBlackAndWhite =
            device.path("supportsBlackAndWhite")
            .asBoolean(false);

            result.add(
            new ScannerDevice(
            id,
            name,
            driver,
            supportsFlatbed,
            supportsFeeder,
            supportsDuplex,
            supportsColor,
            supportsGrayscale,
            supportsBlackAndWhite
            )
            );
      }
    }

    /*
     * Ergebnis dauerhaft im Service speichern.
     */
    cachedScanners = new ArrayList<>(result);

    return new ArrayList<>(cachedScanners);
  }

  /**
   * Erzwingt eine erneute Scanner-Erkennung.
   *
   * Die Bridge selbst bleibt dabei laufen.
   */
  public synchronized List<ScannerDevice> refreshScanners() throws Exception
  {

    cachedScanners = null;

    return getScanners();
  }

  /**
   * Führt einen Scan über die laufende Bridge durch.
   */
  public synchronized Path scan(ScannerDevice scanner, ScanOptions options,
      Path output) throws Exception
  {

    if (scanner == null)
    {

      throw new IllegalArgumentException("Kein Scanner angegeben.");
    }

    if (options == null)
    {

      throw new IllegalArgumentException("Keine Scan-Optionen angegeben.");
    }

    if (output == null)
    {

      throw new IllegalArgumentException("Keine Ausgabedatei angegeben.");
    }

    Path absoluteOutput = output.toAbsolutePath();

    Path parent = absoluteOutput.getParent();

    if (parent != null)
    {

      Files.createDirectories(parent);
    }

    /*
     * Scan-Request aufbauen.
     */
    BridgeScanRequest request = new BridgeScanRequest();

    request.command = "scan";

    request.device = scanner.getId();

    request.dpi = options.getDpi();

    request.source = bridgeSource(options.getSource());

    request.color = bridgeColor(options.getBitDepth());

    request.output = absoluteOutput.toString();

    String json = mapper.writeValueAsString(request);

    JsonNode response;

    try
    {

      response = send(json);

    }
    catch (Exception ex)
    {

      throw new IOException(
          "Scanner konnte nicht gescannt werden.\n\n" + ex.getMessage(), ex);
    }

    JsonNode data = response.path("Data");

    String file = data.path("file").asText(absoluteOutput.toString());

    Path result = Path.of(file);

    if (!Files.exists(result))
    {

      throw new IOException("Die Scanner-Bridge meldete einen "
          + "erfolgreichen Scan, aber die PDF-Datei " + "existiert nicht:\n"
          + result);
    }

    return result;
  }

  /**
   * Bricht einen laufenden Scan ab.
   *
   * Die Bridge bleibt dabei bewusst am Leben.
   */
  public synchronized void cancel()
  {

    /*
     * Wichtig:
     *
     * Wir beenden NICHT die Bridge.
     *
     * Dadurch kann sie für den nächsten Scan weiterverwendet werden.
     */
    if (runningProcess != null && runningProcess.isAlive())
    {

      /*
       * Aktuell kann die Bridge selbst den Scan abbrechen. Falls später ein
       * expliziter cancel-Befehl implementiert wird, sollte dieser hier
       * gesendet werden.
       */
    }
  }

  /**
   * Beendet die Scanner-Bridge endgültig.
   *
   * Diese Methode sollte beim Beenden des Plugins bzw. von Jameica aufgerufen
   * werden.
   */
  public synchronized void shutdown()
  {

    cleanupBridge();
  }

  /**
   * Räumt die Bridge-Ressourcen auf.
   */
  private synchronized void cleanupBridge()
  {

    if (bridgeWriter != null)
    {

      try
      {
        bridgeWriter.close();
      }
      catch (Exception ignored)
      {
      }

      bridgeWriter = null;
    }

    if (bridgeReader != null)
    {

      try
      {
        bridgeReader.close();
      }
      catch (Exception ignored)
      {
      }

      bridgeReader = null;
    }

    if (runningProcess != null)
    {

      try
      {

        if (runningProcess.isAlive())
        {
          runningProcess.destroy();
        }

      }
      catch (Exception ignored)
      {
      }

      runningProcess = null;
    }
  }

  /**
   * Quelle für die Scanner-Bridge.
   */
  private String bridgeSource(ScanOptions.Source source)
  {

    switch (source)
    {

      case GLASS:
        return "flatbed";

      case DUPLEX:
        return "duplex";

      case FEEDER:
      default:
        return "adf";
    }
  }

  /**
   * Farbe für die Scanner-Bridge.
   */
  private String bridgeColor(ScanOptions.BitDepth depth)
  {

    switch (depth)
    {

      case GRAY:
        return "gray";

      case BW:
        /*
         * Die Bridge unterstützt aktuell bewusst kein echtes BW.
         */
        return "color";

      case COLOR:
      default:
        return "color";
    }
  }

  /**
   * Einfaches Request-Objekt.
   */
  private static class BridgeRequest
  {

    public String Command;

    BridgeRequest(String command)
    {

      this.Command = command;
    }
  }

  /**
   * Scan-Request.
   */
  private static class BridgeScanRequest
  {

    public String command;

    public String device;

    public int dpi;

    public String source;

    public String color;

    public String output;
  }
}