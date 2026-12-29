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

    private static bool Reusable(string folder, string[] manifest) {
        try { Verify(folder, manifest); return true; }
        catch (InvalidDataException) { return false; }
        catch (FileNotFoundException) { return false; }
        catch (DirectoryNotFoundException) { return false; }
    }

    // jpackage 的可见窗口属于子进程。仅检查本次缓存内的同名程序。
    private static bool WindowReady(string executable) {
        var candidates = Process.GetProcessesByName("StarNexus");
        try {
            foreach (var candidate in candidates) {
                try {
                    if (candidate.MainWindowHandle != IntPtr.Zero && candidate.MainWindowTitle == "StarNexus" &&
                        String.Equals(candidate.MainModule.FileName, executable, StringComparison.OrdinalIgnoreCase) &&
                        candidate.Responding) return true;
                } catch (InvalidOperationException) { }
                  catch (System.ComponentModel.Win32Exception) { }
            }
            return false;
        } finally {
            foreach (var candidate in candidates) candidate.Dispose();
        }
    }

    private static volatile string status = "正在检查运行环境…";
    private static volatile bool finished;
    private static void Splash() {
        Application.EnableVisualStyles();
        using (var form = new Form { Text = "StarNexus · 启动", Width = 360, Height = 114,
                StartPosition = FormStartPosition.CenterScreen, FormBorderStyle = FormBorderStyle.FixedDialog,
                ControlBox = false, Icon = System.Drawing.Icon.ExtractAssociatedIcon(Application.ExecutablePath) })
        using (var timer = new Timer { Interval = 120 }) {
            var label = new Label { Left = 20, Top = 15, Width = 310, Text = status };
            form.Controls.Add(label);
            form.Controls.Add(new ProgressBar { Left = 20, Width = 310, Top = 43, Height = 6, Style = ProgressBarStyle.Marquee });
            timer.Tick += delegate { label.Text = status; if (finished) form.Close(); };
            timer.Start();
            Application.Run(form);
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
            var ui = new System.Threading.Thread(Splash) { IsBackground = true };
            ui.SetApartmentState(System.Threading.ApartmentState.STA);
            ui.Start();
            using (var gate = new System.Threading.Mutex(false, @"Local\StarNexus.Portable.Extract")) {
                try { gate.WaitOne(); } catch (System.Threading.AbandonedMutexException) { }
                try {
                    bool exists = Directory.Exists(folder);
                    if (!exists || !Reusable(folder, manifest)) {
                        status = exists ? "正在修复运行文件…" : "首次启动，正在解包…";
                        string stage = Path.Combine(root, Guid.NewGuid().ToString("N"));
                        using (var payload = assembly.GetManifestResourceStream("app.zip"))
                        using (var archive = new ZipArchive(payload, ZipArchiveMode.Read)) {
                            archive.ExtractToDirectory(stage);
                        }
                        status = "正在校验新文件…";
                        Verify(stage, manifest);
                        string backup = folder + ".damaged-" + Guid.NewGuid().ToString("N");
                        if (exists) Directory.Move(folder, backup);
                        try { Directory.Move(stage, folder); }
                        catch {
                            if (exists && !Directory.Exists(folder)) Directory.Move(backup, folder);
                            throw;
                        }
                    }
                } finally { gate.ReleaseMutex(); }
            }
            var start = new ProcessStartInfo(Path.Combine(folder, "StarNexus.exe"));
            start.UseShellExecute = false;
            start.WorkingDirectory = folder;
            start.EnvironmentVariables["STARNEXUS_PORTABLE"] = "1";

            status = "正在打开 StarNexus…";
            using (var process = Process.Start(start)) {
                for (int i = 0; i < 240 && !process.WaitForExit(250); i++) {
                    if (WindowReady(start.FileName)) break;
                }
                finished = true;
                process.WaitForExit();
                return process.ExitCode;
            }
        } catch (Exception error) {
            finished = true;
            MessageBox.Show(error.Message, "StarNexus", MessageBoxButtons.OK, MessageBoxIcon.Error);
            return 1;
        }
    }
}
