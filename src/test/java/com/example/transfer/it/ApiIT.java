package com.example.transfer.it;

import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.specification.RequestSpecification;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.oneOf;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.notNullValue;

/**
 * 外部参照 API の結合テスト（SPEC 8章）。target/transfer.war を実際の WildFly コンテナにデプロイし、
 * PostgreSQL（初期データ投入済み）と組み合わせて REST Assured で呼び出す。
 * 認証情報は開発用の架空ユーザー（.env.sample 参照）。
 */
class ApiIT {

    private static final String DEV_PASSWORD = "Passw0rd!";
    private static final Network NETWORK = Network.newNetwork();

    @SuppressWarnings("resource")
    private static final PostgreSQLContainer<?> DB = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("transfer").withUsername("transfer").withPassword("transfer-it")
            .withNetwork(NETWORK).withNetworkAliases("db");

    @SuppressWarnings("resource")
    private static final GenericContainer<?> APP = new GenericContainer<>(new ImageFromDockerfile("transfer-it", true)
            .withFileFromPath("Dockerfile", Path.of("Dockerfile"))
            .withFileFromPath("docker/wildfly-config.cli", Path.of("docker/wildfly-config.cli"))
            .withFileFromPath("target/transfer.war", Path.of("target/transfer.war")))
            .withNetwork(NETWORK)
            .withEnv("DB_HOST", "db").withEnv("DB_PORT", "5432").withEnv("DB_NAME", "transfer")
            .withEnv("DB_USER", "transfer").withEnv("DB_PASSWORD", "transfer-it")
            .withExposedPorts(8080)
            .waitingFor(Wait.forHttp("/transfer/login.xhtml").forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(4)));

    @BeforeAll
    static void start() {
        assertThat(Files.exists(Path.of("target/transfer.war")))
                .as("先に package フェーズで war を作ること").isTrue();
        DB.start();
        APP.start();
        RestAssured.baseURI = "http://" + APP.getHost();
        RestAssured.port = APP.getMappedPort(8080);
        RestAssured.basePath = "/transfer/api/v1";
    }

    @AfterAll
    static void stop() {
        APP.stop();
        DB.stop();
        NETWORK.close();
    }

    private static RequestSpecification client() {
        return given().auth().preemptive().basic("api-client", DEV_PASSWORD).accept(ContentType.JSON);
    }

    @Test
    void 予約を1件取得できる() {
        client().get("/transfers/2").then()
                .statusCode(200).contentType(ContentType.JSON)
                .body("id", equalTo(2))
                .body("status", equalTo("APPROVED"))
                .body("fromAccount.branchCode", equalTo("001"))
                .body("fromAccount.number", equalTo("1000001"))
                .body("to.bankCode", equalTo("9101"))
                .body("to.bankName", equalTo("みなと架空銀行"))
                .body("to.branchName", equalTo("駅前支店"))
                .body("to.holderName", equalTo("タナカ　ケンタ"))
                .body("amount", equalTo(120000))
                .body("fee", equalTo(220))
                .body("scheduledDate", matchesPattern("\\d{4}-\\d{2}-\\d{2}"))
                .body("createdAt", matchesPattern("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}(:\\d{2})?\\+09:00"));
    }

    @Test
    void 存在しない予約は404() {
        client().get("/transfers/999999").then()
                .statusCode(404).contentType(ContentType.JSON)
                .body("status", equalTo(404)).body("code", notNullValue());
    }

    @Test
    void 不正なIDや条件は400() {
        client().get("/transfers/abc").then().statusCode(400).contentType(ContentType.JSON)
                .body("status", equalTo(400));
        client().queryParam("status", "UNKNOWN").get("/transfers").then().statusCode(400);
        client().queryParam("from", "2026-13-01").get("/transfers").then().statusCode(400);
        client().queryParam("accountNo", "12345").get("/transfers").then().statusCode(400);
    }

    @Test
    void 状態と口座番号で検索できる() {
        client().queryParam("status", "EXECUTED,FAILED").get("/transfers").then()
                .statusCode(200)
                .body("size()", lessThanOrEqualTo(100))
                .body("status", everyItem(oneOf("EXECUTED", "FAILED")))
                .body("status", hasItem("FAILED"));
        client().queryParam("accountNo", "1000001").get("/transfers").then()
                .statusCode(200)
                .body("fromAccount.number", everyItem(is("1000001")))
                .body("id", hasItem(2));
    }

    @Test
    void 金融機関と支店を検索できる() {
        client().queryParam("q", "みなと").get("/banks").then()
                .statusCode(200)
                .body("bankCode", hasItem("9101"))
                .body("find { it.bankCode == '9101' }.ownBank", is(true));
        client().get("/banks/9101/branches").then()
                .statusCode(200)
                .body("branchCode", hasItem("001"))
                .body("$", hasSize(org.hamcrest.Matchers.greaterThanOrEqualTo(3)));
    }

    @Test
    void 認証なしは401のJSON() {
        given().accept(ContentType.JSON).get("/transfers/2").then()
                .statusCode(401).contentType(ContentType.JSON)
                .body("status", equalTo(401));
        given().auth().preemptive().basic("api-client", "wrong-password").get("/transfers/2").then()
                .statusCode(401);
    }

    @Test
    void 画面利用者の権限ではAPIを使えない() {
        given().auth().preemptive().basic("operator01", DEV_PASSWORD).accept(ContentType.JSON)
                .get("/transfers/2").then().statusCode(403);
    }
}
