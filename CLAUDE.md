# CLAUDE.md — transfer-sample

架空の銀行「みなと架空銀行」の振込予約管理システム。社内で Claude Code による開発・改修を試すためのサンプルアプリ。
実在の銀行・顧客・口座とは無関係で、データはすべて架空。

## 最初に読むもの
- 仕様: `SPEC.md`（迷ったらこれが正。仕様にないことは勝手に決めず、`DECISIONS.md` に判断を書き残す）
- 実装計画: `IMPLEMENTATION_PLAN.md`（フェーズ順に進める。今どのフェーズかを確認してから着手）
- 判断記録: `DECISIONS.md`（過去の判断。同じ論点を蒸し返さない）

## 技術スタック（固定。変更する場合は人に確認）
- Jakarta EE 10（Platform）/ Java 17 / Maven（Maven Wrapper 同梱）
- AP サーバ: WildFly（Jakarta EE 10 対応の安定版）。Docker で起動
- 画面: Jakarta Faces（Facelets）。JavaScript フレームワークは使わない
- ロジック: CDI + `@Stateless` EJB（トランザクション境界は service 層）
- 永続化: Jakarta Persistence（JPA）。DB は PostgreSQL（Docker Compose）。DDL は Flyway で起動時に適用
- API: Jakarta REST + JSON-B / バッチ: Jakarta Batch / 認証: Jakarta Security（フォーム認証）
- テスト: JUnit 5, Mockito, AssertJ, REST Assured, Testcontainers, JaCoCo
- ベンダー固有 API（`org.jboss.*` 等）は使わない。どうしても必要な設定は `src/main/webapp/WEB-INF/` 配下の設定ファイル1か所に集約する

## コマンド
- DB 起動: `docker compose up -d db`
- ビルド: `./mvnw -q package`
- 単体テスト: `./mvnw -q test`
- 結合テスト込み: `./mvnw -q verify`（Testcontainers を使うため Docker が必要）
- アプリ起動: `docker compose up -d`（WildFly に war をデプロイ。http://localhost:8080/transfer/）
- カバレッジ: `target/site/jacoco/index.html`

## パッケージ構成（守ること）
```
com.example.transfer
├── web        // Faces の Backing Bean（@Named @ViewScoped 等）、画面用 DTO
├── api        // REST リソース、API 用 DTO、例外マッパー
├── service    // 業務ロジック（@Stateless）。トランザクション境界
├── domain     // JPA エンティティ、列挙型、値オブジェクト
├── repository // DAO（EntityManager を直接使うのはここだけ）
├── batch      // Jakarta Batch の ItemReader / ItemProcessor / ItemWriter
└── common     // 例外、営業日カレンダー、日時取得（Clock）、監査ログ、ユーティリティ
```
- 依存の向き: `web`/`api`/`batch` → `service` → `repository` → `domain`。逆向き・層飛ばし禁止（web から repository を呼ばない）
- `domain` は他の層に依存しない

## コーディング規約
- 金額は `long`（円単位）。`double`/`float` 禁止。`BigDecimal` も使わない（円未満が発生しないため）
- 日付・時刻は `java.time` のみ。現在時刻は必ず `common.SystemClock`（`java.time.Clock` を CDI で注入）経由で取得し、`LocalDate.now()` を直接呼ばない（テストで日付を固定するため）
- 営業日判定は必ず `BusinessCalendarService` を使う。土日判定を自前で書かない
- 手数料計算は `FeeCalculator` に集約する。他クラスで手数料を計算しない
- 状態遷移は `TransferStatus` の遷移メソッド経由で行い、`setStatus` を外から直接呼ばない
- 業務エラーは `BusinessException`（メッセージ ID 付き）を投げる。メッセージ本文は `messages.properties` に置く
- 画面・メッセージ・コメントは日本語、識別子は英語
- Claude Code の応答（説明・確認の質問・完了報告・コミットメッセージ）は日本語で行う。確認したいことがあるときも日本語で聞く
- ログに口座番号・氏名をそのまま出さない（マスク関数 `Masking` を使う）

## 変更時の約束
- 仕様に関わる変更には必ずテストを追加・更新する。既存テストを弱める・削除する・`@Disabled` にする場合は理由を PR 説明に書き、人の確認を取る
- DDL の変更は `src/main/resources/db/migration/V{連番}__{内容}.sql` を追加する（既存ファイルは書き換えない）
- 1 つの作業が終わったら `./mvnw -q verify` が通ることを確認してから完了報告する
- 完了報告には「変更したファイル」「追加したテスト」「確認したこと」「未確認・懸念点」を書く
- 仕様の解釈に迷った点、仕様書にない判断をした点は `DECISIONS.md` に日付付きで追記する

## やらないこと
- `git push`、ブランチ削除、`docker system prune` などの破壊的操作は人に確認してから
- 実在する銀行名・金融機関コード・個人情報らしいデータの作成
- 外部 SaaS・外部 API への接続
- `.env` の中身の表示・コミット（`.env.sample` を参照）
