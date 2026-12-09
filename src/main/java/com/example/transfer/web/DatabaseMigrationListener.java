package com.example.transfer.web;

import com.example.transfer.common.DatabaseMigrator;
import jakarta.annotation.Resource;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * アプリ起動時に DB マイグレーションを適用する（DECISIONS.md D03・D10）。
 */
@WebListener
public class DatabaseMigrationListener implements ServletContextListener {

    static final String MIGRATION_DIR = "/WEB-INF/classes/db/migration/";

    @Resource(lookup = "java:app/jdbc/transfer")
    DataSource dataSource;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        DatabaseMigrator.migrate(dataSource, loadScripts(event.getServletContext()));
    }

    static Map<String, String> loadScripts(ServletContext context) {
        Map<String, String> scripts = new TreeMap<>();
        Set<String> paths = context.getResourcePaths(MIGRATION_DIR);
        if (paths == null) {
            return scripts;
        }
        for (String path : paths) {
            if (!path.endsWith(".sql")) {
                continue;
            }
            try (InputStream in = context.getResourceAsStream(path)) {
                scripts.put(path.substring(path.lastIndexOf('/') + 1), new String(in.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException e) {
                throw new UncheckedIOException("マイグレーションを読み込めません: " + path, e);
            }
        }
        return scripts;
    }
}
