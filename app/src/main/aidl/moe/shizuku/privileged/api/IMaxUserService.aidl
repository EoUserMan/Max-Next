package moe.shizuku.privileged.api;

interface IMaxUserService {
    String getRuntimeInfo();
    String runDiagnostic(String commandId);
    String[] listDirectory(String path);
    String executeShell(String commandLine);
    String createDirectory(String path);
    String deletePath(String path);
    String renamePath(String path, String newName);
    String copyPath(String source, String destination);
    String movePath(String source, String destination);
}