package com.payinsight.xml;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.InputStream;

/** Opens an XML/XSD file from the classpath first, then from the project directory. */
public final class XmlResourceUtil {

    private XmlResourceUtil() {
    }

    public static InputStream open(String path) throws Exception {

        InputStream input = Thread.currentThread()
                .getContextClassLoader()
                .getResourceAsStream(path);

        if (input != null) {
            return input;
        }

        File file = new File(path);
        if (file.exists()) {
            return new FileInputStream(file);
        }

        throw new FileNotFoundException("Resource not found: " + path);
    }
}
