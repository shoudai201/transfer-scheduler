package com.example.furikomi.testsupport;

import com.example.furikomi.common.DatabaseMigrator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * 結合テスト（DB）の共通基盤。PostgreSQL コンテナを 1 つ起動し、本番と同じ DatabaseMigrator で V1/V2 を流す。
 * テストは互いのデータに干渉しないよう、それぞれ自分用の口座・予約を作って使うこと。
 */
public final class PostgresTestSupport {

    private static PostgreSQLContainer<?> container;
    private static EntityManagerFactory emf;

    private PostgresTestSupport() {
    }

    public static synchronized EntityManagerFactory emf() {
        if (emf == null) {
            container = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("furikomi").withUsername("furikomi").withPassword("furikomi-test")
                    .withEnv("TZ", "Asia/Tokyo");
            container.start();
            PGSimpleDataSource ds = new PGSimpleDataSource();
            ds.setUrl(container.getJdbcUrl());
            ds.setUser(container.getUsername());
            ds.setPassword(container.getPassword());
            DatabaseMigrator.migrate(ds, loadMigrations());
            emf = Persistence.createEntityManagerFactory("furikomi-it", Map.of(
                    "jakarta.persistence.jdbc.url", container.getJdbcUrl(),
                    "jakarta.persistence.jdbc.user", container.getUsername(),
                    "jakarta.persistence.jdbc.password", container.getPassword(),
                    "jakarta.persistence.jdbc.driver", "org.postgresql.Driver"));
        }
        return emf;
    }

    static Map<String, String> loadMigrations() {
        Path dir = Path.of("src/main/resources/db/migration");
        Map<String, String> scripts = new TreeMap<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".sql")).toList()) {
                scripts.put(p.getFileName().toString(), Files.readString(p, StandardCharsets.UTF_8));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return scripts;
    }

    /** 1 トランザクションで処理して結果を返す。 */
    public static <T> T inTx(EntityManager em, Function<EntityManager, T> work) {
        EntityTransaction tx = em.getTransaction();
        tx.begin();
        try {
            T result = work.apply(em);
            tx.commit();
            return result;
        } catch (RuntimeException e) {
            if (tx.isActive()) {
                tx.rollback();
            }
            throw e;
        } finally {
            em.clear();
        }
    }

    public static void runInTx(EntityManager em, Consumer<EntityManager> work) {
        inTx(em, (Function<EntityManager, Void>) e -> {
            work.accept(e);
            return null;
        });
    }
}
