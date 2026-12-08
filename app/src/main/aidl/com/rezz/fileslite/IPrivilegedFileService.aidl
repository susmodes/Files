package com.rezz.fileslite;

interface IPrivilegedFileService {
    String[] listDirectory(String path);
    String readText(String path);
    boolean writeText(String path, String content);
    boolean copyPath(String source, String destination);
    boolean movePath(String source, String destination);
    boolean deletePath(String path);
    String[] searchFiles(String root, String query);
    void destroy();
}
