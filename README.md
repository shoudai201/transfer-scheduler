# transfer-scheduler（furikomi-sample）

架空の銀行「みなと架空銀行」の振込予約管理システム。窓口担当者が振込を「予約」として登録し、承認を経て、実行予定日の夜間バッチで実行する。

社内で Claude Code による開発・改修を試すためのサンプルアプリで、実在の銀行・顧客・口座とは無関係。データはすべて架空。

- 仕様: [SPEC.md](SPEC.md)
- 開発ルール（Claude Code 向け）: [CLAUDE.md](CLAUDE.md)

## 技術スタック

Jakarta EE 10 / Java 17 / Maven / WildFly / PostgreSQL。画面は Jakarta Faces、ロジックは CDI + Stateless EJB、永続化は JPA、API は Jakarta REST、バッチは Jakarta Batch、認証は Jakarta Security。
層構造は「画面 → Service(EJB) → Repository(DAO) → DB」。詳細は SPEC.md の 1.5・1.6 を参照。

## 起動手順

```
docker compose up -d db     # 1. DB を起動
./mvnw -q package           # 2. ビルド
docker compose up -d        # 3. WildFly に war をデプロイ
```

画面: http://localhost:8080/furikomi/ （開発用ユーザーのパスワードは `.env.sample` を参照）

テスト: `./mvnw -q test`（単体） / `./mvnw -q verify`（結合込み。Docker が必要）

## 進め方の目安

- 作業はブランチで行い、差分とテスト結果を PR として残す
- 仕様に関わる変更にはテストを追加する。既存テストを弱める・削除する場合は理由を書き、人の確認を取る
- 完了の条件は `./mvnw -q verify` が通ること
