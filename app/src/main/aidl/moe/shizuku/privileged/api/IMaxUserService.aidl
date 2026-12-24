package moe.shizuku.privileged.api;

interface IMaxUserService {
    boolean requestAccess(String packageName, int requestedUid);
    boolean isAccessGranted(int requestedUid);
    boolean grantAccess(int requestedUid);
    boolean revokeAccess(int requestedUid);
    String[] getAccessRequests();
    String[] getGrantedApps();
    String getRuntimeInfo();
    String runDiagnostic(String commandId);
    String[] listDirectory(String path);
    String executeShell(String commandLine);
    String createDirectory(String path);
    String deletePath(String path);
    String renamePath(String path, String newName);
    String copyPath(String source, String destination);
    String movePath(String source, String destination);
    String readTextFile(String path);
    String writeTextFile(String path, String content);
    String getFileInfo(String path);
    String[] searchFiles(String root, String query);
    String createZip(String source, String destinationZip);
    String extractZip(String sourceZip, String destinationDirectory);
    String trashPath(String path);
    String[] listTrash();
    String restoreTrash(String trashId);
    String permanentlyDeleteTrash(String trashId);
    String createVersionedBackup(String source, String backupDirectory);
    String[] listBackupVersions(String backupDirectory);
    String forceStopPackage(String packageName);
}