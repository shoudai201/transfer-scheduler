# 実装計画（furikomi-sample）

仕様は [SPEC.md](SPEC.md)、判断の記録は [DECISIONS.md](DECISIONS.md) を参照。
フェーズは上から順に進める。各フェーズの完了条件は「`./mvnw -q verify` が通ること」と「下表の成果物がそろっていること」。

## 現在のフェーズ

**全フェーズ完了**（2026-12-09）。以降は改修課題（SPEC 14章、CHALLENGES_SEEDING.md）に進む

## フェーズ一覧

| フェーズ | 内容 | 主な成果物 | 状態 |
| --- | --- | --- | --- |
| 1 | 基盤 | `pom.xml`、Maven Wrapper、`Dockerfile`、`docker-compose.yml`、`.env.sample`、`V1__init.sql`、`V2__seed.sql`、Flyway 起動処理、CI（`.github/workflows/ci.yml`） | 完了 |
| 2 | ドメイン・共通 | JPA エンティティ、`TransferStatus`（遷移定義）、`FeeCalculator`、`BusinessCalendarService`、`SystemClock`、`Masking`、`BusinessException`、`messages.properties`、それぞれの単体テスト | 完了 |
| 3 | 認証・照会 | フォーム認証＋Basic 認証、DB IdentityStore、共通テンプレート、SC01〜SC04 | 完了 |
| 4 | 振込予約 | 登録（SC05〜SC07）、一覧・詳細・取消（SC08〜SC09）、承認・差戻し（SC10）、監査ログ記録、入力チェックの単体テスト | 完了 |
| 5 | バッチ・帳票・監査 | Jakarta Batch `transferExecutionJob`、BATCH_RUN_HISTORY、SC13、取引明細 CSV（SC11）、監査ログ画面（SC12）、実行・並行実行の結合テスト | 完了 |
| 6 | 外部 API・仕上げ | REST API（8章）、例外マッパー、REST Assured による API テスト（WildFly コンテナ）、`MANUAL_TEST.md`、README 更新 | 完了 |

## テストの置き場所

| 種類 | 命名 | 実行 | 内容 |
| --- | --- | --- | --- |
| 単体 | `*Test.java` | `./mvnw test`（surefire） | Mockito でリポジトリを差し替える。DB・コンテナ不要 |
| 結合（DB） | `*IT.java`（`it` 以外のパッケージ） | `./mvnw verify`（failsafe） | Testcontainers の PostgreSQL に Flyway で V1/V2 を流し、Java SE の JPA（Hibernate）で repository・service を動かす |
| 結合（API） | `com.example.furikomi.it.*IT.java` | `./mvnw verify`（failsafe） | Testcontainers で war 入りの WildFly と PostgreSQL を起動し、REST Assured で 8章の API を叩く |
