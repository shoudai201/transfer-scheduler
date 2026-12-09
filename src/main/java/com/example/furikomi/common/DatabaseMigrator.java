package com.example.furikomi.common;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.ResourceProvider;
import org.flywaydb.core.api.output.MigrateResult;
import org.flywaydb.core.api.resource.LoadableResource;

import javax.sql.DataSource;
import java.io.Reader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

/**
 * Flyway で DB マイグレーション（db/migration の V{n}__*.sql）を適用する。
 * AP サーバ上ではクラスパス走査に頼らず、呼び出し側が集めた SQL（ファイル名→本文）を渡す（DECISIONS.md D10）。
 */
public final class DatabaseMigrator {

    private static final Logger LOG = Logger.getLogger(DatabaseMigrator.class.getName());

    private DatabaseMigrator() {
    }

    /**
     * @param scripts ファイル名（例: V1__init.sql）→ SQL 本文
     * @return 適用したマイグレーション数
     */
    public static int migrate(DataSource dataSource, Map<String, String> scripts) {
        MigrateResult result = Flyway.configure(DatabaseMigrator.class.getClassLoader())
                .dataSource(dataSource)
                .resourceProvider(new InMemoryResourceProvider(scripts))
                .javaMigrationClassProvider(List::of)
                .load()
                .migrate();
        LOG.info(() -> "DB マイグレーションを適用しました: " + result.migrationsExecuted + " 件（現在の版: "
                + result.targetSchemaVersion + "）");
        return result.migrationsExecuted;
    }

    /** 渡された SQL だけを Flyway に見せる ResourceProvider。 */
    static final class InMemoryResourceProvider implements ResourceProvider {

        private final Map<String, LoadableResource> resources = new TreeMap<>();

        InMemoryResourceProvider(Map<String, String> scripts) {
            scripts.forEach((name, sql) -> resources.put(name, new InMemoryResource(name, sql)));
        }

        @Override
        public LoadableResource getResource(String name) {
            String fileName = name.substring(name.lastIndexOf('/') + 1);
            return resources.get(fileName);
        }

        @Override
        public Collection<LoadableResource> getResources(String prefix, String[] suffixes) {
            List<LoadableResource> found = new ArrayList<>();
            for (LoadableResource r : resources.values()) {
                String fileName = r.getFilename();
                if (fileName.startsWith(prefix) && Arrays.stream(suffixes).anyMatch(fileName::endsWith)) {
                    found.add(r);
                }
            }
            return found;
        }
    }

    static final class InMemoryResource extends LoadableResource {

        private final String fileName;
        private final String sql;

        InMemoryResource(String fileName, String sql) {
            this.fileName = fileName;
            this.sql = sql;
        }

        @Override
        public Reader read() {
            return new StringReader(sql);
        }

        @Override
        public String getAbsolutePath() {
            return "db/migration/" + fileName;
        }

        @Override
        public String getAbsolutePathOnDisk() {
            return getAbsolutePath();
        }

        @Override
        public String getFilename() {
            return fileName;
        }

        @Override
        public String getRelativePath() {
            return fileName;
        }
    }
}
