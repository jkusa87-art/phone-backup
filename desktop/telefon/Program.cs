using System.Text;
using MediaDevices;

// telefon.exe lista | skan <id> <plik wyniku> | kopiuj <id> <plik planu>
// Tylko odczyt telefonu. Wynik idzie wierszami na wyjście, pola rozdziela tabulator.
Console.OutputEncoding = new UTF8Encoding(false);
var outp = new StreamWriter(Console.OpenStandardOutput(), new UTF8Encoding(false)) { AutoFlush = true };
static string One(string? s) => (s ?? "").Replace('\t', ' ').Replace('\r', ' ').Replace('\n', ' ').Trim();
static long Unix(DateTime? d) => d is { Year: > 1980 } x ? new DateTimeOffset(x).ToUnixTimeSeconds() : 0;
var manager = MediaDeviceManager.Instance;
MediaDevice Open(string id)
{
    var d = (manager.GetDevices() ?? []).FirstOrDefault(x => x.DeviceId == id) ?? throw new IOException("brak telefonu");
    d.Connect(MediaDeviceAccess.GenericRead); return d;
}
try
{
    switch (args.Length > 0 ? args[0] : "")
    {
        case "lista":
            foreach (var d in manager.GetDevices() ?? [])
            {
                string name = "", maker = "", model = ""; int roots = -1;
                try { name = d.FriendlyName ?? ""; } catch { }
                try { maker = d.Manufacturer ?? ""; } catch { }
                try { model = d.Description ?? ""; } catch { }
                try { d.Connect(MediaDeviceAccess.GenericRead); try { model = d.Model ?? model; } catch { } roots = d.GetDirectoryInfo(@"\").EnumerateDirectories().Count(); d.Disconnect(); } catch { }
                outp.WriteLine(string.Join('\t', "telefon", One(d.DeviceId), One(name), One(maker), One(model), roots));
            }
            outp.WriteLine("koniec"); return 0;
        case "skan" when args.Length == 3:
            {
                using var d = Open(args[1]); using var w = new StreamWriter(args[2], false, new UTF8Encoding(false));
                int n = 0, bad = 0; var last = Environment.TickCount64; var stack = new Stack<MediaDirectoryInfo>();
                foreach (var r in d.GetDirectoryInfo(@"\").EnumerateDirectories()) stack.Push(r);
                while (stack.Count > 0)
                {
                    var dir = stack.Pop();
                    try
                    {
                        foreach (var x in dir.EnumerateFileSystemInfos())
                        {
                            if (x is MediaDirectoryInfo sub)
                            {
                                var low = sub.FullName.Replace('/', '\\').ToLowerInvariant();
                                if (low.EndsWith(@"\android\data") || low.EndsWith(@"\android\obb") || low.EndsWith(@"\.thumbnails") || low.EndsWith(@"\lost.dir")) continue;
                                stack.Push(sub); continue;
                            }
                            if (x is not MediaFileInfo f || f.Name.StartsWith(".trashed-") || f.Name.StartsWith(".pending-") || f.Name == ".nomedia") continue;
                            w.WriteLine(string.Join('\t', f.FullName, f.Length, Unix(f.LastWriteTime ?? f.CreationTime))); n++;
                            if (Environment.TickCount64 - last > 300) { last = Environment.TickCount64; outp.WriteLine($"plikow\t{n}"); }
                        }
                    }
                    catch (Exception e) { bad++; outp.WriteLine($"pominiety\t{One(dir.FullName)}\t{One(e.Message)}"); if (bad > 50 && n == 0) throw; }
                }
                w.Flush(); outp.WriteLine($"koniec\t{n}"); return 0;
            }
        case "kopiuj" when args.Length == 3:
            {
                using var d = Open(args[1]); int row = 0, inRow = 0;
                foreach (var line in File.ReadLines(args[2], Encoding.UTF8))
                {
                    var p = line.Split('\t'); if (p.Length < 3) continue; int i = row++;
                    outp.WriteLine($"start\t{i}");
                    var part = p[1] + ".part";
                    for (int attempt = 0; ; attempt++)
                    {
                        try
                        {
                            Directory.CreateDirectory(Path.GetDirectoryName(p[1])!);
                            d.GetFileInfo(p[0]).CopyTo(part, true);
                            long size = new FileInfo(part).Length, want = long.Parse(p[2]);
                            if (want > 0 && size != want && size == 0) throw new IOException("pusty plik");
                            File.Move(part, p[1], true);
                            if (p.Length > 3 && long.TryParse(p[3], out var t) && t > 0) try { File.SetLastWriteTimeUtc(p[1], DateTimeOffset.FromUnixTimeSeconds(t).UtcDateTime); } catch { }
                            outp.WriteLine($"ok\t{i}\t{size}"); inRow = 0; break;
                        }
                        catch (Exception e)
                        {
                            try { File.Delete(part); } catch { }
                            if (attempt < 2) { Thread.Sleep(700 * (attempt + 1)); continue; }
                            outp.WriteLine($"blad\t{i}\t{One(e.Message)}");
                            if (++inRow >= 8) { outp.WriteLine("przerwane\ttelefon nie odpowiada"); return 2; } // odłączony albo zablokowany
                            break;
                        }
                    }
                }
                outp.WriteLine("koniec"); return 0;
            }
        default: outp.WriteLine("przerwane\tzle polecenie"); return 1;
    }
}
catch (Exception e) { outp.WriteLine("przerwane\t" + One(e.Message)); return 2; }
