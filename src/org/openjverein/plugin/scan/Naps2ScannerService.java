package org.openjverein.plugin.scan;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import de.willuhn.logging.Logger;

public class Naps2ScannerService
{

  private final ObjectMapper mapper = new ObjectMapper();

  // Die Bridge bleibt während der gesamten Lebensdauer dieses Service-Objekts
  // laufen.
  private Process runningProcess;

  private BufferedWriter bridgeWriter;

  private BufferedReader bridgeReader;

  private List<ScannerDevice> cachedScanners;

  /**
   * Liefert das passende .NET-Runtime-Kürzel.
   */
  private String getRuntime()
  {
    String os = System.getProperty("os.name").toLowerCase();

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

  private Path findBridge() throws IOException
  {
    try
    {
      String executable = System.getProperty("os.name").toLowerCase()
          .contains("win") ? "scanner-bridge.exe" : "scanner-bridge";

      String resource = "scanner/" + getRuntime() + "/" + executable;

      URL url = ScannerPlugin.class.getClassLoader().getResource(resource);

      if (url == null)
      {
        // Im Target Ordner suchen beim Start aus Eclipse
        url = ScannerPlugin.class.getClassLoader()
            .getResource("target/plugin/" + resource);
      }

      if (url == null)
      {
        throw new IOException("Scanner-Bridge nicht gefunden:\n" + resource);
      }

      if (!"file".equals(url.getProtocol()))
      {
        throw new IOException(
            "Scanner-Bridge liegt nicht als Datei vor:\n" + url);
      }

      Path path = Path.of(url.toURI());

      if (!Files.isExecutable(path) && !path.toFile().setExecutable(true))
      {
        throw new IOException("Scanner-Bridge ist nicht ausführbar:\n" + path);
      }

      return path;
    }
    catch (URISyntaxException e)
    {
      throw new IOException("Fehler beim finden der Scanner-Bridge", e);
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

    // stdout = ausschließlich JSON
    // stderr = Fehlermeldungen/Debug
    pb.redirectErrorStream(false);

    Process process = pb.start();

    runningProcess = process;

    bridgeWriter = new BufferedWriter(new OutputStreamWriter(
        process.getOutputStream(), StandardCharsets.UTF_8));

    bridgeReader = new BufferedReader(new InputStreamReader(
        process.getInputStream(), StandardCharsets.UTF_8));

    Logger.info("Scan-Bridge gestartet: " + bridge);
  }

  /**
   * Sendet eine Anfrage an die Bridge. Die Bridge wird bei Bedarf einmalig
   * gestartet.
   * 
   * @throws IOException
   */
  private synchronized JsonNode send(String json) throws IOException
  {
    // Bridge nur starten, wenn sie noch nicht läuft.
    startBridge();

    // Anfrage senden.
    bridgeWriter.write(json);
    bridgeWriter.newLine();
    bridgeWriter.flush();

    // Genau eine JSON-Antwort lesen.
    String response = bridgeReader.readLine();

    if (response == null)
    {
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
   * 
   * @throws IOException
   */
  public synchronized List<ScannerDevice> getScanners() throws IOException
  {
    if (cachedScanners != null)
    {
      return new ArrayList<>(cachedScanners);
    }
    return discoverScanners();
  }

  /**
   * Sucht erneut nach Scannern
   * 
   * @return
   * @throws IOException
   * @throws Exception
   */
  public synchronized List<ScannerDevice> discoverScanners() throws IOException
  {
    // Scanner erstmalig erkennen.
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

        boolean supportsFlatbed = device.path("supportsFlatbed")
            .asBoolean(true);
        boolean supportsFeeder = device.path("supportsFeeder").asBoolean(false);
        boolean supportsDuplex = device.path("supportsDuplex").asBoolean(false);
        boolean supportsColor = device.path("supportsColor").asBoolean(true);
        boolean supportsGrayscale = device.path("supportsGrayscale")
            .asBoolean(true);
        boolean supportsBlackAndWhite = device.path("supportsBlackAndWhite")
            .asBoolean(false);

        result.add(new ScannerDevice(id, name, driver, supportsFlatbed,
            supportsFeeder, supportsDuplex, supportsColor, supportsGrayscale,
            supportsBlackAndWhite));

        Logger.info("Scanner gegefunden: " + name);
      }
    }

    // Ergebnis dauerhaft im Service speichern.
    cachedScanners = new ArrayList<>(result);

    return new ArrayList<>(cachedScanners);
  }

  /**
   * Führt einen Scan über die laufende Bridge durch.
   */
  public synchronized Path scan(ScannerDevice scanner, ScanOptions options,
      Path output) throws IOException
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

    // Scan-Request aufbauen.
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
    catch (IOException ex)
    {
      throw new IOException(
          "Scanner konnte nicht gescannt werden.\n" + ex.getMessage(), ex);
    }

    JsonNode data = response.path("Data");
    String file = data.path("file").asText(absoluteOutput.toString());
    Path result = Path.of(file);
    if (!Files.exists(result))
    {
      throw new IOException("Die Scanner-Bridge meldete einen "
          + "erfolgreichen Scan, aber die PDF-Datei existiert nicht:\n"
          + result);
    }

    Logger.info("Scan durchgeführt");

    return result;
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
      catch (IOException ignored)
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
      catch (IOException ignored)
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
        // Die Bridge unterstützt aktuell bewusst kein echtes BW.
        return "gray";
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
    @SuppressWarnings("unused")
    public String Command;

    BridgeRequest(String command)
    {
      this.Command = command;
    }
  }

  /**
   * Scan-Request.
   */
  @SuppressWarnings("unused")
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
