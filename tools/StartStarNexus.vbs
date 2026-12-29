Option Explicit
Dim shell, status
Set shell = CreateObject("WScript.Shell")
With CreateObject("Scripting.FileSystemObject")
    shell.CurrentDirectory = .GetParentFolderName(.GetParentFolderName(WScript.ScriptFullName))
End With
status = shell.Run("%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe -NoProfile -NonInteractive -ExecutionPolicy RemoteSigned -WindowStyle Hidden -File ""tools\StartStarNexus.ps1""", 0, True)
WScript.Quit status
