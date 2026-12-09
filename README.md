# transfer-scheduler（furikomi-sample）

架空の銀行「みなと架空銀行」の振込予約管理システム。窓口担当者が振込を「予約」として登録し、承認を経て、実行予定日の夜間バッチで実行する。

社内で Claude Code による開発・改修を試すためのサンプルアプリで、実在の銀行・顧客・口座とは無関係。データはすべて架空。

- 仕様: [SPEC.md](SPEC.md)
- 開発ルール（Claude Code 向け）: [CLAUDE.md](CLAUDE.md)
- 実装計画: [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) / 判断記録: [DECISIONS.md](DECISIONS.md) / 画面の手動テスト: [MANUAL_TEST.md](MANUAL_TEST.md)

## 技術スタック

Jakarta EE 10 / Java 17 / Maven / WildFly / PostgreSQL。画面は Jakarta Faces、ロジックは CDI + Stateless EJB、永続化は JPA、API は Jakarta REST、バッチは Jakarta Batch、認証は Jakarta Security。
層構造は「画面 → Service(EJB) → Repository(DAO) → DB」。詳細は SPEC.md の 1.5・1.6 を参照。

## 起動手順

```
cp .env.sample .env                      # 0. 初回のみ（値はすべて開発用の架空の値）
docker compose up -d db                  # 1. DB を起動
./mvnw -q package -DskipTests            # 2. ビルド（target/furikomi.war）
docker compose up -d --build             # 3. war 入りの WildFly イメージを作って起動
```

- 起動時に Flyway が `V1__init.sql`（テーブル）と `V2__seed.sql`（初期データ）を適用する。初期データの日付は DB 作成日からの相対日付
- war を作り直したら `docker compose up -d --build` で再デプロイする
- 初期データから始め直す: `docker compose down -v`（開発用 DB のデータは消える）

画面: http://localhost:8080/furikomi/ （開発用ユーザーのパスワードは `.env.sample` を参照）

開発用ユーザー: `operator01`・`operator02`（担当者）、`approver01`（承認者）、`api-client`（外部 API）

外部 API の例: `curl -u api-client:{パスワード} http://localhost:8080/furikomi/api/v1/transfers/1`

テスト:

- `./mvnw -q test`: 単体テスト
- `./mvnw -q verify`: 結合テスト込み。Docker が必要（Testcontainers で PostgreSQL と WildFly を起動）
- カバレッジ: `target/site/jacoco/index.html`
- 画面の確認手順: [MANUAL_TEST.md](MANUAL_TEST.md)

## 進め方の目安

- 作業はブランチで行い、差分とテスト結果を PR として残す
- 仕様に関わる変更にはテストを追加する。既存テストを弱める・削除する場合は理由を書き、人の確認を取る
- 完了の条件は `./mvnw -q verify` が通ること
