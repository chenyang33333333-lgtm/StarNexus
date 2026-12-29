using System;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Reflection;
using System.Security.Cryptography;
using System.Windows.Forms;

internal static class StarNexusPortable {
    private static string Hash(Stream stream) {
        using (var sha = SHA256.Create()) {
            return BitConverter.ToString(sha.ComputeHash(stream)).Replace("-", "");
        }
    }

    // 只复用与内嵌清单逐文件一致的运行目录，不覆盖用户改过的内容。
    private static void Verify(string folder, string[] manifest) {
        foreach (string line in manifest) {
            string path = Path.Combine(folder, line.Substring(65));
            using (var file = File.OpenRead(path)) {
                if (Hash(file) != line.Substring(0, 64))
                    throw new InvalidDataException("运行文件校验失败：" + path);
            }
        }
    }

    [STAThread]
    private static int Main() {
        try {
            var assembly = Assembly.GetExecutingAssembly();
            string local = Environment.GetEnvironmentVariable("LOCALAPPDATA");
            if (String.IsNullOrWhiteSpace(local) || !Path.IsPathRooted(local))
                local = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
            string root = Path.Combine(local, "StarNexus", "Runtime");
            string folder;
            string[] manifest;
            using (var input = assembly.GetManifestResourceStream("files.sha256")) {
                folder = Path.Combine(root, Hash(input).Substring(0, 32));
                input.Position = 0;
                using (var reader = new StreamReader(input)) {
                    manifest = reader.ReadToEnd().Split(new[] { '\r', '\n' }, StringSplitOptions.RemoveEmptyEntries);
                }
            }
            Directory.CreateDirectory(root);
            using (var gate = new System.Threading.Mutex(false, @"Local\StarNexus.Portable.Extract")) {
                try { gate.WaitOne(); } catch (System.Threading.AbandonedMutexException) { }
                try {
                    if (!Directory.Exists(folder)) {
                        string stage = Path.Combine(root, Guid.NewGuid().ToString("N"));
                        using (var payload = assembly.GetManifestResourceStream("app.zip"))
                        using (var archive = new ZipArchive(payload, ZipArchiveMode.Read)) {
                            archive.ExtractToDirectory(stage);
                        }
                        Verify(stage, manifest);
                        Directory.Move(stage, folder);
                    } else {
                        Verify(folder, manifest);
                    }
                } finally { gate.ReleaseMutex(); }
            }
            var start = new ProcessStartInfo(Path.Combine(folder, "StarNexus.exe"));
            start.UseShellExecute = false;
            start.WorkingDirectory = folder;
            start.EnvironmentVariables["STARNEXUS_PORTABLE"] = "1";
            using (var process = Process.Start(start)) {
                process.WaitForExit();
                return process.ExitCode;
            }
        } catch (Exception error) {
            MessageBox.Show(error.Message, "StarNexus", MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        }
    }
}
