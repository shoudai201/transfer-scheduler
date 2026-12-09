# 振込予約管理システム（transfer-sample）仕様書

版: 1.2（2026-12-09）
対象: Claude Code による実装・改修の試行用サンプルアプリ

---

## 1. 概要

架空の銀行「みなと架空銀行」（以下、当行）の窓口担当者が、顧客から依頼された振込を「予約」として登録し、承認を経て、実行予定日の夜間バッチで実行するシステム。

振込先は当行（自行）と、他の架空銀行（他行）の両方。他行宛ては銀行・支店マスタから選択する。

### 1.1 スコープ

| 対象 | 内容 |
| --- | --- |
| 含む | ログイン、顧客・口座照会、振込予約の登録・承認・取消・一覧、夜間実行バッチ、取引明細CSV出力、予約照会API、監査ログ |
| 含まない | 実際の他行との資金決済（全銀ネット等）。他行宛て振込は「当行口座から出金し、決済待ちとして記録する」までを扱う |
| 含まない | 顧客自身が操作するインターネットバンキング画面、口座開設、入金処理（初期データとバッチ以外で残高は増えない） |

### 1.2 用語

| 用語 | 意味 |
| --- | --- |
| 振込元口座 | 当行の顧客口座。ここから出金する |
| 振込先 | 受取人の銀行・支店・科目・口座番号・名義 |
| 自行宛て | 振込先銀行が当行のもの |
| 他行宛て | 振込先銀行が当行以外のもの |
| 実行予定日 | 振込を実行する日（営業日） |
| 予約 | 実行予定日にまだ実行されていない振込依頼 |
| 営業日 | 土日・祝日・年末年始（12/31〜1/3）以外の日。営業日カレンダーマスタで管理 |

### 1.3 背景と方針

本アプリは、社内の開発者が「自分たちの技術スタックで Claude Code はどこまで使えるか」を体感するための試走用サンプルである。新規開発ではなく、既存コードの「読解→改修→テスト→レビュー」という日常業務に近い流れを試すことを狙う。

- 顧客コード・本番データは使わない。架空の業務アプリで完結させる
- 公開サンプルをそのまま使わない理由:
  - WildFly kitchensink 等は小さすぎて改修課題を作れない
  - Eclipse Cargo Tracker は DDD 色が強く、社内でよくある「画面→EJB/Service→DAO→DB」の層構造と作風が違う
- 自作する理由: 改修課題（バグ・仕様追加・技術的負債）を意図的に仕込め、正解と評価基準を事前に用意できる。業務ドメインを金融寄りにすることで、参加者が仕様を即座に理解できる
- 規模: 画面・REST API・バッチ・帳票相当（CSV）を一通り持ち、本体コード 3,000〜5,000 行程度に抑える
- 改修課題の仕込みは本仕様の範囲外（`CHALLENGES_SEEDING.md` を参照）。本仕様書は「課題を仕込む前の正しい状態」を定義する

### 1.4 機能一覧

| ID | 機能 | 利用者 | 概要 | 詳細 |
| --- | --- | --- | --- | --- |
| F01 | ログイン・権限 | 全員 | OPERATOR / APPROVER の 2 ロール（外部 API 用に API_CLIENT）。Jakarta Security のフォーム認証 | 2章, SC01〜SC02 |
| F02 | 顧客・口座照会 | 担当者 | 顧客名・口座番号で検索し、残高と直近取引を表示 | SC03〜SC04 |
| F03 | 振込予約登録 | 担当者 | 振込元口座・振込先（銀行/支店/口座）・金額・実行予定日を入力。手数料を自動計算 | 5章, SC05〜SC07 |
| F04 | 振込予約承認 | 承認者 | 一定金額以上（100万円）は承認必須。承認 / 差戻し | 4章, SC10 |
| F05 | 振込予約一覧・取消 | 担当者 | 状態で絞り込み、実行前なら取消可 | SC08〜SC09 |
| F06 | 夜間振込実行バッチ | システム | 実行予定日が当日かつ承認済の予約を実行し、残高を更新。営業日判定あり | 9章, SC13 |
| F07 | 取引明細CSV出力 | 担当者 | 期間指定で取引明細を CSV 出力（Shift_JIS） | 7章, SC11 |
| F08 | 外部公開API | 外部システム | 予約状態照会の REST API（JSON） | 8章 |
| F09 | 監査ログ | システム | 登録・承認・取消・実行の操作履歴を記録 | 10章, SC12 |

### 1.5 技術スタック

基本線は Jakarta EE 10 + Java 17。社内案件で使っている版に合わせた構成で、下表は固定（変更する場合は人に確認する）。

| 区分 | 採用 | 備考 |
| --- | --- | --- |
| 仕様 | Jakarta EE 10（Platform） | 移行課題用に `javax` 版（Java EE 8）のブランチも用意する。EE 11（Jakarta Data 等）への移行自体を改修課題の一つにする |
| Java | 17（LTS） | 21 へのバージョンアップも課題化できる |
| AP サーバ | WildFly（Jakarta EE 10 対応の安定版） | Docker イメージで起動。ベンダー固有の設定は `src/main/webapp/WEB-INF/` 配下の 1 ファイルに集約し、`org.jboss.*` 等のベンダー固有 API は使わない |
| 画面 | Jakarta Faces（Facelets） | JavaScript フレームワークは使わない |
| ロジック | CDI + `@Stateless` EJB | トランザクション境界は service 層 |
| 永続化 | Jakarta Persistence（JPA） | JPQL を基本とし、必要な箇所のみネイティブ SQL |
| API | Jakarta REST + JSON-B | |
| バッチ | Jakarta Batch | F06 |
| 認証 | Jakarta Security（フォーム認証、DB IdentityStore） | 外部 API は Basic 認証 |
| DB | PostgreSQL（Docker Compose） | 初期データは SQL スクリプトで投入（12章） |
| DB マイグレーション | Flyway | war に同梱し、アプリ起動時に `db/migration` の SQL を適用する |
| ビルド | Maven（Maven Wrapper 同梱） | |
| テスト | JUnit 5, Mockito, AssertJ, REST Assured, Testcontainers（結合）, JaCoCo | 初期状態でカバレッジ 50% 程度に留め、テスト追加を課題化する（14章） |
| CI | GitHub Actions（または社内 GitLab CI） | ビルドとテストを自動実行し、`./mvnw verify` が通ることを完了条件にする（15章） |

起動手順は `docker compose up` → `./mvnw package` → デプロイの 3 ステップ以内に収め、README に記載する（13章）。

### 1.6 パッケージ構成

社内でよくある層構造に寄せる。

```
com.example.transfer
├── web        // Faces の Backing Bean、画面用 DTO
├── api        // REST リソース、API 用 DTO、例外マッパー
├── service    // 業務ロジック（@Stateless）。トランザクション境界
├── domain     // JPA エンティティ、列挙型、値オブジェクト
├── repository // DAO（EntityManager を直接使うのはここだけ）
├── batch      // Jakarta Batch の ItemReader / ItemProcessor / ItemWriter
└── common     // 例外、営業日カレンダー、日時取得（Clock）、監査ログ、ユーティリティ
```

- 依存の向き: `web` / `api` / `batch` → `service` → `repository` → `domain`。逆向き・層飛ばしは禁止（web から repository を呼ばない）
- `domain` は他の層に依存しない

---

## 2. 利用者とロール

| ロール | コード | できること |
| --- | --- | --- |
| 窓口担当者 | OPERATOR | 顧客・口座照会、予約の登録・取消・一覧、CSV出力 |
| 承認者 | APPROVER | OPERATOR のすべて＋予約の承認・差戻し、監査ログ閲覧 |
| システム | — | 夜間バッチ、外部API |

- 自分が登録した予約を自分で承認することはできない（承認者であっても不可）
- 認証は Jakarta Security のフォーム認証。ユーザーは APP_USER テーブルで管理し、パスワードはハッシュ化（PBKDF2）して保存する
- 外部API は Basic 認証の専用ユーザー（ロール API_CLIENT）でアクセスする

---

## 3. 業務の流れ

1. 窓口担当者が顧客を検索し、振込元口座を選ぶ
2. 振込先（銀行・支店・科目・口座番号・名義）、金額、実行予定日を入力する
3. システムが手数料を計算し、確認画面を出す。担当者が確定すると予約が登録される
4. 金額が承認基準額（100万円）以上なら「承認待ち」、未満なら即「承認済」になる
5. 承認者が承認待ちの予約を承認または差戻しする
6. 実行予定日の夜間（22:00 想定、手動起動も可）にバッチが承認済の予約を実行する
   - 振込元口座から「金額＋手数料」を出金し、取引明細を記録する
   - 自行宛ての場合、振込先口座に「金額」を入金し、取引明細を記録する
   - 他行宛ての場合、入金は行わず予約を「実行済（他行決済待ち）」として記録する
   - 残高不足など実行できない場合は「実行エラー」とし、理由を記録する
7. 実行前の予約は、登録者または承認者が取り消せる

---

## 4. 振込予約の状態遷移

| 現在の状態 | 操作 | 次の状態 | 操作できる人 |
| --- | --- | --- | --- |
| （新規） | 登録 | REGISTERED 登録済 | OPERATOR / APPROVER |
| REGISTERED | 承認要否判定（金額 < 100万円。承認不要） | APPROVED 承認済 | システム（登録処理内で連続して遷移） |
| REGISTERED | 承認要否判定（金額 ≥ 100万円。承認必須） | PENDING_APPROVAL 承認待ち | システム（登録処理内で連続して遷移） |
| PENDING_APPROVAL | 承認 | APPROVED | APPROVER（登録者以外） |
| PENDING_APPROVAL | 差戻し（理由必須） | REJECTED 差戻し | APPROVER（登録者以外） |
| PENDING_APPROVAL / APPROVED | 取消 | CANCELLED 取消 | 登録者 または APPROVER |
| APPROVED | バッチ実行成功 | EXECUTED 実行済 | システム |
| APPROVED | バッチ実行失敗 | FAILED 実行エラー | システム |

- 状態の流れは `REGISTERED` → `PENDING_APPROVAL` → `APPROVED` → `EXECUTED`。分岐として `REJECTED`・`CANCELLED`・`FAILED`（残高不足など）を持つ。少額の予約は承認を経ず、登録時点で `APPROVED` になる
- REGISTERED は登録直後の一時的な状態で、同じ登録トランザクション内で承認要否を判定して次の状態へ遷移する（利用者が REGISTERED の予約を目にすることはないが、状態履歴・監査ログには記録する）
- REJECTED / CANCELLED / EXECUTED / FAILED は終端状態。以後の操作は不可
- 差戻しされた予約を直したい場合は、新規に登録し直す（差戻し予約の複製機能は任意）
- 実行予定日当日の 21:00 以降は、取消・承認・差戻しを受け付けない（バッチとの競合防止）
- 実行予定日を過ぎても PENDING_APPROVAL のままの予約は、その日のバッチで CANCELLED（理由「承認期限切れ」）にする
- 状態遷移は `TransferStatus` 列挙型（または専用クラス）に遷移可否を定義し、許可されない遷移は `BusinessException` とする

---

## 5. 業務ルール

### 5.1 手数料

FEE_MASTER で管理する（初期値は下表）。境界は「3万円未満」「3万円以上」。30,000円ちょうどは「3万円以上」。

| 区分 | 3万円未満 | 3万円以上 |
| --- | --- | --- |
| 自行・同一支店宛て | 0円 | 0円 |
| 自行・他支店宛て | 110円 | 220円 |
| 他行宛て | 330円 | 550円 |

- 手数料は振込元口座から金額と別に出金する（「金額＋手数料」を出金）
- 手数料は登録時に計算して予約に保存する。実行時に再計算しない（登録後にマスタが変わっても登録時の手数料を使う）

### 5.2 金額

- 1円以上、1億円以下（99,999,999円まで。1億円は不可）
- 承認基準額: 1,000,000円以上は承認必須（設定値として外出し）

### 5.3 実行予定日

- 登録日の翌営業日以降、登録日から60日以内
- 営業日のみ指定可能。非営業日を指定した場合は入力エラーとし、翌営業日を提案メッセージに含める
- 当日実行は不可

### 5.4 振込先

- 銀行コード 4桁、支店コード 3桁、科目（普通/当座）、口座番号 7桁（数字）
- 名義は全角カタカナ・全角英数字・全角スペース・一部記号（（）．－／）で 30 文字以内
- 自行宛ての場合、振込先口座が当行に実在し、解約されていないことを登録時にチェックする
- 他行宛ての場合、銀行・支店がマスタに存在すれば口座の実在チェックはしない
- 振込元と振込先が同一口座の場合はエラー

### 5.5 残高

- 登録時は残高チェックをしない（実行時にチェックする）。ただし登録時点で「金額＋手数料」が残高を超える場合は警告メッセージを出す（登録は可能）
- 実行時に残高 < 金額＋手数料 なら FAILED（理由コード INSUFFICIENT_BALANCE）
- 残高更新は ACCOUNT.version による楽観ロックで行う。競合時は 3 回までリトライし、それでも失敗したら FAILED（理由コード CONFLICT）

### 5.6 実行順

同一日・同一振込元口座に複数の予約がある場合、予約ID の昇順に実行する。

---

## 6. 画面仕様

全画面共通: ヘッダーにログインユーザー名・ロール・ログアウト。エラーは画面上部にまとめて表示し、該当項目を赤枠にする。

| ID | 画面 | URL | ロール |
| --- | --- | --- | --- |
| SC01 | ログイン | /login.xhtml | 全員 |
| SC02 | メニュー | /index.xhtml | 全員 |
| SC03 | 顧客検索 | /customer/search.xhtml | 全員 |
| SC04 | 口座詳細 | /account/detail.xhtml?no= | 全員 |
| SC05 | 振込予約 入力 | /reservation/input.xhtml | 全員 |
| SC06 | 振込予約 確認 | /reservation/confirm.xhtml | 全員 |
| SC07 | 振込予約 完了 | /reservation/complete.xhtml | 全員 |
| SC08 | 振込予約 一覧 | /reservation/list.xhtml | 全員 |
| SC09 | 振込予約 詳細 | /reservation/detail.xhtml?id= | 全員 |
| SC10 | 承認待ち一覧 | /approval/list.xhtml | APPROVER |
| SC11 | 取引明細CSV出力 | /report/csv.xhtml | 全員 |
| SC12 | 監査ログ | /audit/list.xhtml | APPROVER |
| SC13 | バッチ手動実行 | /admin/batch.xhtml | APPROVER |

### SC03 顧客検索
- 条件: 氏名カナ（部分一致）、口座番号（完全一致）、店番。いずれか1つ以上必須
- 結果: 顧客ID、氏名、氏名カナ、口座（店番-科目-口座番号）一覧。最大100件、超えたら絞り込みを促すメッセージ

### SC04 口座詳細
- 口座情報（店番・科目・口座番号・名義・残高・状態）
- 直近30件の取引明細（新しい順）
- この口座の未実行予約（PENDING_APPROVAL / APPROVED）
- 「この口座から振込予約」ボタン → SC05 へ振込元を引き継ぐ

### SC05 振込予約 入力
| 項目 | 入力 | 必須 | チェック |
| --- | --- | --- | --- |
| 振込元口座 | SC04 から引継ぎ（表示のみ） | ○ | 状態が有効 |
| 振込先銀行 | 銀行名かカナで検索して選択 | ○ | BANK に存在 |
| 振込先支店 | 選択した銀行の支店から選択 | ○ | BRANCH に存在 |
| 科目 | 普通 / 当座 | ○ | |
| 口座番号 | テキスト | ○ | 数字7桁 |
| 受取人名義 | テキスト | ○ | 5.4 の文字種・30文字以内 |
| 金額 | テキスト（カンマ可） | ○ | 5.2 |
| 実行予定日 | 日付 | ○ | 5.3 |
| メモ | テキスト | | 100文字以内 |

- 「確認へ」で全チェックを行い、手数料を計算して SC06 へ

### SC06 確認
- 入力内容、手数料、出金合計（金額＋手数料）、承認要否を表示
- 残高不足見込みなら警告表示
- 「確定」で登録（二重送信防止トークン必須）、「戻る」で SC05（入力値保持）

### SC07 完了
- 予約ID、状態を表示

### SC08 一覧
- 条件: 状態（複数選択）、実行予定日（範囲）、振込元口座番号、登録者
- 列: 予約ID、実行予定日、振込元、振込先（銀行名・支店名・口座）、金額、手数料、状態、登録者
- 20件ごとのページング、実行予定日の昇順

### SC09 詳細
- 予約の全項目、状態履歴（監査ログから抽出）
- 操作ボタン: 取消（条件を満たす場合のみ表示）

### SC10 承認待ち一覧
- PENDING_APPROVAL のみ。自分が登録したものは承認ボタンを非活性
- 承認 / 差戻し（差戻し時は理由入力 200文字以内必須）

### SC11 CSV出力
- 条件: 口座番号、期間（最大93日）
- 形式: 7章

### SC12 監査ログ
- 条件: 期間、操作者、操作種別、対象ID。新しい順、50件ページング

### SC13 バッチ手動実行
- 処理日を指定して夜間実行バッチを起動。実行履歴（開始・終了・処理件数・成功/失敗件数）を表示

---

## 7. 取引明細CSV

- 文字コード Shift_JIS（Windows-31J）、改行 CRLF、ヘッダー行あり
- ファイル名 `torihiki_{口座番号}_{開始日yyyyMMdd}_{終了日yyyyMMdd}.csv`

| 列 | 内容 | 例 |
| --- | --- | --- |
| 取引日時 | yyyy/MM/dd HH:mm:ss | 2026/12/10 22:00:05 |
| 区分 | 入金 / 出金 | 出金 |
| 金額 | 数値（カンマなし） | 50000 |
| 取引後残高 | 数値 | 1234567 |
| 摘要 | テキスト | フリコミ ヤマダ タロウ |

- 値にカンマ・ダブルクォート・改行を含む場合はダブルクォートで囲み、内部の `"` は `""` にする

---

## 8. 外部API（REST, JSON）

ベースパス: `/transfer/api/v1`。認証: Basic（API_CLIENT ロール）。

| メソッド | パス | 内容 |
| --- | --- | --- |
| GET | /transfers/{id} | 予約1件の照会 |
| GET | /transfers?accountNo=&status=&from=&to= | 予約の検索（最大100件） |
| GET | /banks?q= | 銀行マスタ検索 |
| GET | /banks/{bankCode}/branches | 支店一覧 |

レスポンス例（GET /transfers/{id}）:
```json
{
  "id": 1024,
  "status": "APPROVED",
  "fromAccount": { "branchCode": "001", "type": "ORDINARY", "number": "1234567" },
  "to": {
    "bankCode": "9102", "bankName": "ヤマテ架空銀行",
    "branchCode": "210", "branchName": "本店",
    "type": "ORDINARY", "number": "7654321", "holderName": "ヤマダ　タロウ"
  },
  "amount": 50000,
  "fee": 550,
  "scheduledDate": "2026-12-10",
  "createdBy": "operator01",
  "createdAt": "2026-12-09T10:15:30+09:00"
}
```

エラー形式（全API共通、RFC 9457 準拠の簡易版）:
```json
{ "type": "about:blank", "title": "Not Found", "status": 404, "detail": "予約が見つかりません", "code": "E-TRF-404" }
```

- 404: 存在しない予約 / 400: パラメータ不正 / 401: 認証失敗
- 日時は ISO-8601（+09:00）、金額は数値

---

## 9. 夜間実行バッチ（Jakarta Batch）

- ジョブ名 `transferExecutionJob`、パラメータ `processDate`（yyyy-MM-dd）
- 処理日が非営業日なら何もせず正常終了
- ステップ:
  1. `expirePending`: 実行予定日 ≤ 処理日 の PENDING_APPROVAL を CANCELLED（承認期限切れ）にする
  2. `executeTransfers`: 実行予定日 = 処理日 の APPROVED を予約ID昇順に実行（チャンクサイズ 10）。1件ごとに独立したトランザクションで処理し、1件の失敗で他を巻き戻さない
- 同じ処理日で再実行しても、実行済の予約を二重に実行しない（冪等）
- 実行結果（開始・終了時刻、対象件数、成功件数、失敗件数）を BATCH_RUN_HISTORY に記録する

---

## 10. 監査ログ

記録する操作: ログイン成功/失敗、予約登録、承認、差戻し、取消、バッチ実行（予約ごとの成功/失敗）、CSV出力、API 照会。

| 項目 | 内容 |
| --- | --- |
| 日時 | 操作日時 |
| 操作者 | ユーザーID（バッチは `SYSTEM`、API はクライアントID） |
| 操作種別 | LOGIN, TRANSFER_REGISTER, TRANSFER_APPROVE など |
| 対象ID | 予約ID / 口座番号 など |
| 内容 | 変更前後の状態など（JSON 文字列）。口座番号は下4桁以外マスク |

- 監査ログは業務処理と同じトランザクションで記録する（業務が巻き戻れば監査ログも巻き戻る）。ただしログイン失敗は別トランザクション

---

## 11. データモデル

DDL は `src/main/resources/db/migration/V1__init.sql` に作成する。

| テーブル | 主な列 |
| --- | --- |
| BANK | bank_code (PK, char4), bank_name, bank_name_kana, is_own_bank (bool) |
| BRANCH | bank_code + branch_code (PK), branch_name, branch_name_kana |
| CUSTOMER | customer_id (PK), name, name_kana, birth_date, created_at |
| ACCOUNT | account_id (PK), customer_id (FK), branch_code, account_type (ORDINARY/CURRENT), account_number (char7), holder_name_kana, balance (bigint), status (ACTIVE/CLOSED), version (int) ※ branch_code+account_type+account_number で一意 |
| TRANSFER_RESERVATION | reservation_id (PK), from_account_id (FK), to_bank_code, to_branch_code, to_account_type, to_account_number, to_holder_name, amount, fee, scheduled_date, status, memo, failure_code, reject_reason, created_by, created_at, approved_by, approved_at, executed_at, version |
| TRANSACTION_HISTORY | transaction_id (PK), account_id (FK), transacted_at, direction (DEPOSIT/WITHDRAWAL), amount, balance_after, description, reservation_id (FK, null可) |
| FEE_MASTER | fee_id (PK), category (SAME_BRANCH/OWN_BANK_OTHER_BRANCH/OTHER_BANK), min_amount, max_amount（null=上限なし）, fee, valid_from |
| BUSINESS_CALENDAR | cal_date (PK), is_business_day, note |
| AUDIT_LOG | audit_id (PK), occurred_at, actor, action, target_id, detail |
| APP_USER | user_id (PK), name, password_hash, role, enabled |
| BATCH_RUN_HISTORY | run_id (PK), job_name, process_date, started_at, ended_at, target_count, success_count, failure_count, status |
| APP_SETTING | setting_key (PK), setting_value（承認基準額など） |

### 11.1 テーブル間の関係

```mermaid
erDiagram
    BANK ||--o{ BRANCH : "has"
    CUSTOMER ||--o{ ACCOUNT : "owns"
    ACCOUNT ||--o{ TRANSFER_RESERVATION : "from_account_id"
    ACCOUNT ||--o{ TRANSACTION_HISTORY : "account_id"
    TRANSFER_RESERVATION |o--o{ TRANSACTION_HISTORY : "reservation_id"
```

- TRANSFER_RESERVATION の振込先（to_bank_code / to_branch_code ほか）は BANK・BRANCH への外部キーを張らず値として保持する（登録後にマスタが変わっても予約の内容を変えないため）。登録時に存在チェックを行う（5.4）
- ACCOUNT は自行の口座のみを持つ。ACCOUNT.branch_code は当行の支店コード
- FEE_MASTER・BUSINESS_CALENDAR・APP_SETTING・APP_USER・AUDIT_LOG・BATCH_RUN_HISTORY は他テーブルへの外部キーを持たない
- 金額・残高は bigint（円単位）。日付は date、日時は timestamp with time zone
- 状態（status）は文字列で保持し、値は 4章の列挙名に一致させる

---

## 12. 初期データ

`V2__seed.sql`（開発用）に投入する。すべて架空。

- 銀行: 当行「みなと架空銀行」(9101, 自行) ＋ 他行 5 行（例: ヤマテ架空銀行 9102、うみかぜ架空信用金庫 9103 など。コードは 9100 番台の架空値のみ）。各銀行に支店 3〜5 件
- 当行支店: 001 本店、002 駅前支店、003 港北支店
- 顧客 20 名、口座 30 件（うち 1 件は CLOSED、1 件は残高 0 円）
- 予約 50 件（全状態を含む。実行予定日は起動日の前後に分散させるため、seed は相対日付で生成するか、起動時に日付を補正する仕組みにする）
- ユーザー: operator01, operator02（OPERATOR）、approver01（APPROVER）、api-client（API_CLIENT）。パスワードは `.env.sample` に記載する開発用の値
- 営業日カレンダー: 2026〜2028年分（土日・日本の祝日・12/31〜1/3 を非営業日）

---

## 13. 非機能要件

| 項目 | 要件 |
| --- | --- |
| 起動 | `docker compose up` 後、手順 3 ステップ以内で画面が開く |
| 性能 | 一覧・検索は初期データ量で 1 秒以内。バッチは 1,000 件を 1 分以内 |
| 排他 | 予約・口座は楽観ロック。画面で競合した場合「他の利用者が更新しました」と表示 |
| セキュリティ | CSRF 対策（Faces 標準）、全画面ログイン必須、SQL はパラメータバインドのみ、XSS は Faces のエスケープに任せ `escape="false"` 禁止 |
| ログ | アプリログは JSON 形式不要。個人情報はマスク |
| 国際化 | 日本語のみ。メッセージは `messages.properties` に集約 |

---

## 14. テスト方針と受入基準

### テストの種類
- 単体テスト（JUnit 5 + Mockito）: `FeeCalculator`、`BusinessCalendarService`、状態遷移、入力チェック、CSV 生成
- 結合テスト（Testcontainers + PostgreSQL）: repository、service のトランザクション、バッチ
- API テスト（REST Assured）: 8章の全エンドポイント。Testcontainers で war 入りの WildFly と PostgreSQL を起動して実行する
- 画面は手動確認（手順を `MANUAL_TEST.md` に書く）

### 受入基準（最低限）
- [ ] 5.1 の手数料表の全区分と境界値（29,999 / 30,000 円）でテストが通る
- [ ] 4章の全遷移と、許可されない遷移が拒否されることのテストが通る
- [ ] 自分の予約を自分で承認できない
- [ ] 非営業日・当日・61日後の実行予定日が拒否される
- [ ] バッチ: 残高不足で FAILED、自行宛てで双方の口座に明細、他行宛てで出金のみ、再実行で二重実行しない
- [ ] 同一口座の予約を並行実行しても残高がマイナスにならない
- [ ] CSV が Shift_JIS・CRLF・エスケープ規則どおり
- [ ] `./mvnw verify` が成功する
- [ ] JaCoCo の行カバレッジは初期状態で 50% 程度に留める（テスト追加を改修課題にするため。カバレッジ目標値による失敗判定は設けない）
- [ ] CI（15章）のワークフローが main ブランチ向け PR で成功する

---

## 15. CI/CD

ビルドとテストを CI で自動実行し、`./mvnw verify` が通ることをマージの条件にする。デプロイ（CD）は本サンプルの範囲外とし、ビルド成果物（war）を保存するところまでを扱う。

### 15.1 基盤

| 項目 | 内容 |
| --- | --- |
| CI サービス | GitHub Actions（社内 GitLab CI に移す場合も、ジョブ構成と完了条件は同じにする） |
| 定義ファイル | `.github/workflows/ci.yml` |
| 実行環境 | `ubuntu-latest`（Testcontainers のため Docker を使える環境） |
| Java | 17（Temurin）。Maven のローカルリポジトリをキャッシュする |
| ビルドツール | 同梱の Maven Wrapper（`./mvnw`）を使い、CI 独自の Maven は使わない |

### 15.2 起動条件

- すべてのブランチへの push
- `main` ブランチ向けの Pull Request（作成・更新時）
- 手動実行（workflow_dispatch）

### 15.3 ジョブ

| 順 | ジョブ | 実行内容 | 失敗時 |
| --- | --- | --- | --- |
| 1 | build | `./mvnw -B -q package -DskipTests`（コンパイルと war 作成） | 以降のジョブを実行しない |
| 2 | test | `./mvnw -B -q test`（単体テスト） | 失敗 |
| 3 | verify | `./mvnw -B -q verify`（Testcontainers + PostgreSQL による結合テスト、REST Assured による API テストを含む） | 失敗 |

- test と verify は build の成功後に実行する
- テストの除外指定（`-DskipTests`、`-Dmaven.test.failure.ignore` 等）は build ジョブ以外で使わない

### 15.4 成果物

ワークフローの成果物（artifact）として次を保存する。テストが失敗した場合も保存する。

| 成果物 | パス |
| --- | --- |
| war | `target/transfer.war` |
| テスト結果 | `target/surefire-reports/`、`target/failsafe-reports/` |
| カバレッジレポート | `target/site/jacoco/` |

- カバレッジは可視化のみで、目標値による失敗判定は設けない（14章）

### 15.5 マージ条件

- `main` ブランチは保護し、CI（test・verify）の成功と人のレビュー承認を Pull Request のマージ条件にする（ブランチ保護の設定はリポジトリ管理者が行う）
- CI を通すためにテストを弱める・削除する・`@Disabled` にする場合は、理由を PR 説明に書き、人の確認を取る

### 15.6 制約

- CI からも外部 SaaS・外部 API には接続しない。例外として、依存ライブラリの取得（Maven Central）とコンテナイメージの取得（PostgreSQL、API テスト用の WildFly）は許可する
- 開発用パスワード等の秘密情報はワークフロー定義に直接書かず、テストでは `.env.sample` の値またはテストコード内の架空値を使う
