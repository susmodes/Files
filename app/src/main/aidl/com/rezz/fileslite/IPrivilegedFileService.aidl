package com.rezz.fileslite;

interface IPrivilegedFileService {
    String[] listDirectory(String path);
    void destroy();
}
