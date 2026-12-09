# 判断記録（DECISIONS）

仕様書（[SPEC.md](SPEC.md)）に書かれていない点、解釈に迷った点の判断を日付付きで残す。
「確認済」は人に確認して決めたもの、「判断」は実装者（Claude Code）が決め、レビューで見直してよいもの。

## 2026-12-09 初期実装

### ドキュメント・運用

| # | 区分 | 内容 |
| --- | --- | --- |
| D01 | 確認済 | 仕様書・計画書・判断記録・手動テスト手順はリポジトリ直下に置く（`SPEC.md`、`IMPLEMENTATION_PLAN.md`、`DECISIONS.md`、`MANUAL_TEST.md`）。CLAUDE.md と SPEC 14章の `docs/` 参照を直下に合わせた |
| D02 | 確認済 | `CHALLENGES_SEEDING.md` は「リポジトリに入れないこと」とあるが、講師用の作業リポジトリなので現状は残す。`training` ブランチ作成時に外す |
| D03 | 確認済 | DB マイグレーションに Flyway（ライブラリ）を追加する。war に同梱し、起動時に適用する（SPEC 1.5 に追記） |
| D04 | 確認済 | API テストは Testcontainers で war 入りの WildFly＋PostgreSQL を起動して REST Assured で実行する。CI で WildFly イメージ（quay.io/wildfly/wildfly）の取得を許可する（SPEC 15.6 に追記） |
| D05 | 確認済 | フェーズごとに `feature/init` ブランチへコミットする。push はしない |

### 基盤・構成

| # | 区分 | 内容 |
| --- | --- | --- |
| D10 | 判断 | Flyway の migration 一覧は `ServletContext#getResourcePaths("/WEB-INF/classes/db/migration/")` で取得して Flyway に渡す。WildFly の VFS 上では Flyway 標準のクラスパス走査に `org.jboss.vfs` が必要になり、ベンダー固有モジュールへの依存を避けるため |
| D11 | 判断 | データソースは標準の `web.xml` `<data-source>`（`java:app/jdbc/transfer`）で定義し、JDBC ドライバは war に同梱する。接続先は環境変数（`${env.DB_HOST:localhost}` 形式）で差し替える |
| D12 | 判断 | WildFly 側の設定（Jakarta Security を有効にする `integrated-jaspi=false`、標準記述子のプロパティ置換）は `docker/wildfly-config.cli` に置き、`Dockerfile` で適用する。アプリ側（`WEB-INF/`）のベンダー固有ファイルは作らない |
| D13 | 判断 | 現在時刻のタイムゾーンは Asia/Tokyo 固定。`common.ClockProducer` が `Clock.system(Asia/Tokyo)` を生成し、`SystemClock` 経由で使う |
| D14 | 判断 | 依存の向きの例外: `domain` は `common` の例外クラス（`BusinessException`・`MessageId`）だけを参照してよい。SPEC 4章「許可されない遷移は BusinessException」を満たすため。`common` のうち DB を使うクラス（`BusinessCalendarService`・`AuditLogger`）は repository を使う |
| D15 | 判断 | 営業日カレンダーにない日付は「非営業日」として扱う（カレンダーは 2026〜2028 年分。範囲外の日付は登録できない） |

### 認証

| # | 区分 | 内容 |
| --- | --- | --- |
| D20 | 判断 | Jakarta Security（EE 10）はアプリ 1 つに認証機構 1 つのため、独自の `HttpAuthenticationMechanism` を 1 つ作り、`/api/*` は Basic 認証、それ以外はフォーム認証（`SecurityContext#authenticate`）として振り分ける。フォーム認証のログイン状態はセッションに保持する |
| D21 | 判断 | APPROVER は「OPERATOR のすべて」ができるため、IdentityStore のグループ問い合わせで APPROVER に OPERATOR も付与する |
| D22 | 判断 | 開発用ユーザーのパスワードは全員共通の開発用値（`.env.sample` に記載）。V2__seed.sql には PBKDF2（PBKDF2WithHmacSHA256）のハッシュだけを入れる |

### 業務ルールの解釈

| # | 区分 | 内容 |
| --- | --- | --- |
| D30 | 判断 | 口座番号（7桁）は「店番＋科目＋口座番号」でのみ一意のため、SC04 の `?no=` は口座ID（内部ID）とする。SC11 の CSV 出力条件は「店番・科目・口座番号」の組で口座を特定する。API の `accountNo` は口座番号（7桁）での絞り込み（複数口座に一致しうる） |
| D31 | 判断 | 「自行・同一支店宛て」は振込先銀行が当行で、振込先支店コードが振込元口座の店番と同じ場合 |
| D32 | 判断 | 楽観ロック競合時の「3 回までリトライ」は、初回＋再試行 3 回（最大 4 回試行）。すべて競合したら FAILED（CONFLICT） |
| D33 | 判断 | 実行時の取引明細は、振込元に「振込金額」と「手数料」（0 円のときは作らない）の 2 行、自行宛ての振込先に「振込金額」の 1 行を記録する。摘要は `フリコミ {受取人名義}`、`フリコミテスウリョウ`、`フリコミ {振込元名義}` |
| D34 | 判断 | 実行時の失敗理由コードは INSUFFICIENT_BALANCE・CONFLICT に加え、振込元口座が解約済みの `FROM_ACCOUNT_CLOSED`、自行宛ての振込先口座が解約済み・不存在の `TO_ACCOUNT_INVALID` を設ける |
| D35 | 判断 | 「実行予定日当日の 21:00 以降は取消・承認・差戻し不可」は、現在日時が「実行予定日 21:00」以降なら不可と判定する（実行予定日を過ぎたものも不可） |
| D36 | 判断 | 二重送信防止トークンは振込予約ウィザード（セッションスコープ）に保持し、確定時に照合して破棄する |
| D37 | 判断 | 初期データの予約・取引の日付は、V2__seed.sql 適用時点の日付（`CURRENT_DATE`）からの相対日付で生成する。実行予定日は営業日カレンダーから営業日を選ぶ |
| D38 | 判断 | 夜間バッチは 22:00（Asia/Tokyo）に EJB タイマーで当日を処理日として起動する。SC13 からも処理日を指定して起動できる |
| D39 | 判断 | バッチの「対象件数」は executeTransfers の対象（処理日が実行予定日の APPROVED）の件数。承認期限切れで取り消した件数は監査ログに記録する |
| D40 | 判断 | 登録時の残高警告は、残高 < 金額＋手数料 のとき（実行時の判定と同じ式） |
| D41 | 判断 | 振込予約ウィザードの入力は、検索で選んだ銀行コード・支店コードの組で行う。金額は「カンマ可」なので数字とカンマ以外を含む場合は入力エラー |
| D42 | 判断 | 初期データに状態 REGISTERED（登録済）の予約は置かない。REGISTERED は登録処理の中で承認要否判定までを同一トランザクションで行うため、確定後に残らない一時状態として扱う（監査ログには「登録済 → 承認済／承認待ち」の履歴が残る） |
| D43 | 判断 | 承認期限切れ（実行予定日を過ぎた承認待ち）は状態 CANCELLED とし、`failure_code` に `APPROVAL_EXPIRED` を記録して利用者の取消と区別する。監査ログの操作種別は `TRANSFER_EXPIRE`、操作者は SYSTEM |
| D44 | 判断 | 登録日時・承認日時は未来の日時にしない。初期データの登録日時は「実行予定日の 3 営業日前、ただし前営業日以前」とする |

### 画面・API・実装上の判断

| # | 区分 | 内容 |
| --- | --- | --- |
| D50 | 判断 | 取引明細 CSV 出力の監査ログは、対象 ID を `ACC-{口座ID}` とし、内容には口座番号をマスクして記録する（予約 ID と区別するため） |
| D51 | 判断 | 日時の画面表示は独自コンバータ `jstDateTime`（Asia/Tokyo）で行う。WildFly の `f:convertDateTime` は `OffsetDateTime` に対して timeZone 指定が効かず UTC で表示されたため |
| D52 | 判断 | API の日付は JSON-B の既定に任せず、ISO 8601 文字列（`yyyy-MM-dd`、`yyyy-MM-ddTHH:mm:ss+09:00`）に明示的に変換して返す。WildFly の JSON-B 実装では java.time が配列や数値で出力されたため |
| D53 | 判断 | JPQL の fetch join には別名を付けない（WildFly の Hibernate は JPA 準拠モードで動き、別名付き fetch join を拒否するため）。結合テストの persistence.xml も同じ準拠モードにそろえる |
| D54 | 判断 | Faces の protected-views は使わない。二重送信防止は D36 のトークンで行い、画面遷移はすべて GET またはフォーム POST とする |
| D55 | 判断 | API の `status` は複数指定可。`status=A&status=B` と `status=A,B` の両方を受け付け、未定義の値は 400 |
| D56 | 判断 | API に 403（認証済みだが API_CLIENT ロールがない）を返すケースを設ける。画面用ユーザー（OPERATOR 等）の Basic 認証は 403 |
| D57 | 判断 | JaCoCo は surefire・failsafe の両方で計測するが、WildFly コンテナ内で動く `api`・`web` は計測対象外になる（初期の行カバレッジは約 44%。SPEC 14章の「50% 程度」の範囲とみなす） |
| D58 | 確認済 | 識別子の `furikomi` を英語の `transfer` に統一する（2026-12-09、依頼による）。対象: パッケージ `com.example.transfer`、war・コンテキストパス `/transfer/`、Maven の artifactId・finalName、JNDI 名 `java:app/jdbc/transfer`、永続化ユニット名、開発用 DB 名・ユーザー・パスワード（`.env.sample`）、Docker・CI の名称、各ドキュメント。既存の開発用 DB は名前が変わるため `docker compose down -v` で作り直す。URL は `/transfer/reservation/list.xhtml` のように重なるが、そのままとする |
| D59 | 確認済 | URL の transfer が重ならないよう、画面のフォルダ transfer/（SC05〜SC09）を reservation/ に改める（例: /transfer/reservation/list.xhtml）。コンテキストパス /transfer/ と API の /transfer/api/v1/transfers は変えない |
| D60 | 確認済 | 画面の日本語入力が文字化けする不具合（顧客検索で「ヤマダ」が ã¤ãã になる）の対処として、web.xml に request-character-encoding / response-character-encoding を UTF-8 で指定する（標準の指定でベンダー固有ではない）。原因は、リクエストの文字コード未指定のまま認証処理などが先にパラメータを読み、ISO-8859-1 として解釈されていたこと |
