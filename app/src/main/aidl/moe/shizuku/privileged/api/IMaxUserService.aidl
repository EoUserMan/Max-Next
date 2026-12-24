package moe.shizuku.privileged.api;

interface IMaxUserService {
    String getRuntimeInfo();
    String runDiagnostic(String commandId);
    String[] listDirectory(String path);
    String executeShell(String commandLine);
}