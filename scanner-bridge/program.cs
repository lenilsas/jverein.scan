using System.Text;
using System.Text.Json;
using NAPS2.Images;
using NAPS2.Images.ImageSharp;
using NAPS2.Pdf;
using NAPS2.Scan;

public class Request
{
    public string? Command { get; set; }
    public string? Device { get; set; }

    public int Dpi { get; set; } = 300;

    public string? Source { get; set; }

    public string? Color { get; set; }

    public string? Output { get; set; }
}

public class Response
{
    public bool Success { get; set; }

    public string? Error { get; set; }

    public object? Data { get; set; }
}

public static class Program
{
    public static async Task Main()
    {
        /*
         * Die Bridge kommuniziert ausschließlich über
         * stdin/stdout mit dem Java-Plugin.
         *
         * Deshalb keine Debug-Ausgaben auf stdout.
         */

        Console.InputEncoding =
            new UTF8Encoding(false);

        Console.OutputEncoding =
            new UTF8Encoding(false);

        using var scanningContext =
            new ScanningContext(
                new ImageSharpImageContext());

        var controller =
            new ScanController(scanningContext);

        string? line;

        while ((line = Console.ReadLine()) != null)
        {
            try
            {
                if (string.IsNullOrWhiteSpace(line))
                    continue;

                line = CleanInput(line);

                if (string.IsNullOrWhiteSpace(line))
                    continue;

                Request? request;

                try
                {
                    request =
                        JsonSerializer.Deserialize<Request>(
                            line,
                            new JsonSerializerOptions
                            {
                                PropertyNameCaseInsensitive = true
                            });
                }
                catch (JsonException ex)
                {
                    WriteResponse(
                        new Response
                        {
                            Success = false,
                            Error =
                                $"Ungültiges JSON: {ex.Message}"
                        });

                    continue;
                }

                if (request == null)
                {
                    WriteResponse(
                        new Response
                        {
                            Success = false,
                            Error =
                                "Ungültige Anfrage."
                        });

                    continue;
                }

                var response =
                    await Execute(
                        controller,
                        scanningContext,
                        request);

                WriteResponse(response);
            }
            catch (Exception ex)
            {
                WriteResponse(
                    new Response
                    {
                        Success = false,
                        Error = ex.ToString()
                    });
            }
        }
    }


    private static string CleanInput(string line)
    {
        /*
         * UTF-8 BOM als echtes Unicode-Zeichen
         */
        line =
            line.TrimStart('\uFEFF');

        /*
         * UTF-8 BOM falsch dekodiert:
         *
         * EF BB BF
         * -> ï » ¿
         */
        line =
            line.TrimStart(
                'ï',
                '»',
                '¿');

        return line.Trim();
    }


    private static async Task<Response> Execute(
        ScanController controller,
        ScanningContext scanningContext,
        Request request)
    {
        return request.Command switch
        {
            "listDevices" =>
                await ListDevices(controller),

            "scan" =>
                await Scan(
                    controller,
                    scanningContext,
                    request),

            _ =>
                new Response
                {
                    Success = false,
                    Error =
                        $"Unbekannter Befehl: {request.Command}"
                }
        };
    }


   private static async Task<Response> ListDevices(
ScanController controller)
{
var devices =
await controller.GetDeviceList();

var result =
    new List<object>();

foreach (var device in devices)
{
    try
    {
        /*
         * Für jeden Scanner die tatsächlichen
         * Fähigkeiten abfragen.
         */
        var capsOptions =
            new ScanOptions
            {
                Device = device
            };

        var caps =
            await controller.GetCaps(capsOptions);

        var paperSourceCaps =
            caps.PaperSourceCaps;

        var flatbedCaps =
            caps.FlatbedCaps;

        var feederCaps =
            caps.FeederCaps;

        /*
         * Farbfähigkeiten möglichst aus der
         * verfügbaren Quelle bestimmen.
         */
        var bitDepthCaps =
            feederCaps?.BitDepthCaps
            ?? flatbedCaps?.BitDepthCaps;

        result.Add(
            new
            {
                id = device.ID,
                name = device.Name,
                driver = device.Driver.ToString(),

                /*
                 * Netzwerk-Scanner
                 */
                network =
                    IsNetworkDevice(device.ID),

                protocol =
                    GetNetworkProtocol(device.ID),

                /*
                 * Scanquellen
                 */
                supportsFlatbed =
                    paperSourceCaps?.SupportsFlatbed
                    ?? false,

                supportsFeeder =
                    paperSourceCaps?.SupportsFeeder
                    ?? false,

                supportsDuplex =
                    paperSourceCaps?.SupportsDuplex
                    ?? false,

                /*
                 * Farbtiefen
                 */
                supportsColor =
                    bitDepthCaps?.SupportsColor
                    ?? true,

                supportsGrayscale =
                    bitDepthCaps?.SupportsGrayscale
                    ?? true,

                supportsBlackAndWhite =
                    bitDepthCaps?.SupportsBlackAndWhite
                    ?? false
            });
    }
    catch (Exception ex)
    {
        /*
         * Falls ein Scanner seine Fähigkeiten nicht
         * abfragen lässt, soll er trotzdem angezeigt
         * werden.
         *
         * Wir verwenden dann sichere Standardwerte.
         */
        result.Add(
            new
            {
                id = device.ID,
                name = device.Name,
                driver = device.Driver.ToString(),

                network =
                    IsNetworkDevice(device.ID),

                protocol =
                    GetNetworkProtocol(device.ID),

                supportsFlatbed = true,
                supportsFeeder = false,
                supportsDuplex = false,

                supportsColor = true,
                supportsGrayscale = true,
                supportsBlackAndWhite = false,

                capabilityError = ex.Message
            });
    }
}

return new Response
{
    Success = true,
    Data = result
};


}

private static bool IsNetworkDevice(
string? id)
{
if (string.IsNullOrEmpty(id))
{
return false;
}

return id.StartsWith(
           "airscan:",
           StringComparison.OrdinalIgnoreCase)
       ||
       id.StartsWith(
           "escl:",
           StringComparison.OrdinalIgnoreCase);


}

private static string? GetNetworkProtocol(
string? id)
{
if (string.IsNullOrEmpty(id))
{
return null;
}

if (id.StartsWith(
        "airscan:",
        StringComparison.OrdinalIgnoreCase))
{
    return "airscan";
}

if (id.StartsWith(
        "escl:",
        StringComparison.OrdinalIgnoreCase))
{
    return "escl";
}

return null;


}

private static bool IsNetworkDevice(
string? id)
{
if (string.IsNullOrEmpty(id))
{
return false;
}

return id.StartsWith(
           "airscan:",
           StringComparison.OrdinalIgnoreCase)
       ||
       id.StartsWith(
           "escl:",
           StringComparison.OrdinalIgnoreCase);


}

private static string? GetNetworkProtocol(
string? id)
{
if (string.IsNullOrEmpty(id))
{
return null;
}

if (id.StartsWith(
        "airscan:",
        StringComparison.OrdinalIgnoreCase))
{
    return "airscan";
}

if (id.StartsWith(
        "escl:",
        StringComparison.OrdinalIgnoreCase))
{
    return "escl";
}

return null;


}


    private static async Task<Response> Scan(
        ScanController controller,
        ScanningContext scanningContext,
        Request request)
    {
        /*
         * Pflichtparameter prüfen
         */

        if (string.IsNullOrWhiteSpace(request.Device))
        {
            return new Response
            {
                Success = false,
                Error =
                    "Kein Scanner angegeben."
            };
        }

        if (string.IsNullOrWhiteSpace(request.Output))
        {
            return new Response
            {
                Success = false,
                Error =
                    "Keine Ausgabedatei angegeben."
            };
        }


        /*
         * DPI validieren
         */

        if (request.Dpi <= 0)
        {
            return new Response
            {
                Success = false,
                Error =
                    "Die Auflösung muss größer als 0 sein."
            };
        }


        /*
         * Scanner suchen
         */

        var devices =
            await controller.GetDeviceList();

        var device =
            devices.FirstOrDefault(
                d => d.ID == request.Device);

        if (device == null)
        {
            return new Response
            {
                Success = false,
                Error =
                    $"Scanner nicht gefunden: {request.Device}"
            };
        }


        /*
         * Scan-Optionen
         *
         * Unterstützt:
         *
         * color -> Farbe
         * gray  -> Graustufen
         */

        var options =
            new ScanOptions
            {
                Device = device,

                Dpi = request.Dpi,

                PageSize = PageSize.A4,

                BitDepth = GetBitDepth(request.Color)
            };


        /*
         * Scanquelle
         *
         * flatbed = Glasfläche
         * adf     = automatischer Dokumenteneinzug
         * duplex  = beidseitiger Einzug
         */

        if (string.Equals(
                request.Source,
                "adf",
                StringComparison.OrdinalIgnoreCase))
        {
            options.PaperSource =
                PaperSource.Feeder;
        }
        else if (string.Equals(
                     request.Source,
                     "duplex",
                     StringComparison.OrdinalIgnoreCase))
        {
            options.PaperSource =
                PaperSource.Duplex;
        }
        else
        {
            options.PaperSource =
                PaperSource.Flatbed;
        }


        /*
         * Ausgabeweg vorbereiten
         */

        var output =
            Path.GetFullPath(
                request.Output);

        var outputDirectory =
            Path.GetDirectoryName(output);

        if (!string.IsNullOrEmpty(
                outputDirectory))
        {
            Directory.CreateDirectory(
                outputDirectory);
        }


        /*
         * Scan durchführen
         */

        var images =
            new List<ProcessedImage>();

        await foreach (
            var image in controller.Scan(options))
        {
            images.Add(image);
        }


        /*
         * Prüfen, ob Seiten geliefert wurden
         */

        if (images.Count == 0)
        {
            return new Response
            {
                Success = false,
                Error =
                    "Der Scanner hat kein Bild geliefert."
            };
        }


        /*
         * PDF erzeugen
         */

        try
        {
            var pdfExporter =
                new PdfExporter(
                    scanningContext);

            var exported =
                await pdfExporter.Export(
                    output,
                    images);

            if (!exported)
            {
                return new Response
                {
                    Success = false,
                    Error =
                        "NAPS2 konnte das PDF nicht erzeugen."
                };
            }
        }
        finally
        {
            /*
             * Gescannte Bilder nach dem PDF-Export
             * freigeben.
             */

            foreach (var image in images)
            {
                image.Dispose();
            }
        }


        /*
         * Ergebnis an Java zurückgeben
         */

        return new Response
        {
            Success = true,

            Data = new
            {
                pages = images.Count,
                file = output
            }
        };
    }


    private static BitDepth GetBitDepth(
        string? color)
    {
        /*
         * Graustufen
         */

        if (string.Equals(
                color,
                "gray",
                StringComparison.OrdinalIgnoreCase))
        {
            return BitDepth.Grayscale;
        }

        /*
         * Standard:
         * Farbe
         */

        return BitDepth.Color;
    }


    private static void WriteResponse(
        Response response)
    {
        var json =
            JsonSerializer.Serialize(
                response);

        Console.WriteLine(json);

        /*
         * Antwort sofort an Java weitergeben.
         */

        Console.Out.Flush();
    }
}
