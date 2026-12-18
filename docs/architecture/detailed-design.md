# バックエンド詳細設計（ドラフト）

## 1. 文書の位置付け

本書は[バックエンド基本設計](basic-design.md)を具体化し、API、アプリケーション内部の責務、データアクセス、外部サービス連携、非同期送信処理の詳細方針を整理するものです。

本書は実装前の設計ドラフトです。基本設計で決まっていない内容は本書でも確定せず、「未決」と明記します。

DBの正式スキーマ、DDL、マイグレーションはDB専用リポジトリを正とします。
本書ではバックエンドから必要とする論理的なデータ契約のみ扱います。

## 2. 設計方針

- API層はHTTPの入出力、認証・認可、入力検証を担当します。
- アプリケーション層はユースケースとトランザクション境界を管理します。
- ドメイン層は送信状態遷移、再送条件、招待の有効性などの業務ルールを表現します。
- インフラストラクチャ層はPostgreSQL、Redis、Pub/Sub、LINE、Google APIとの接続を担当します。
- 外部サービスの応答形式や障害をアプリケーション層へ直接漏らさず、内部の結果型・エラー分類へ変換します。
- 機密情報をログに記録せず、ログにはリクエストID、操作名、結果分類など必要最小限の情報を出力します。

### 論理的な処理構成

```mermaid
flowchart TB
    Controller[REST Controller]
    Auth[認証・認可]
    UseCase[Application Use Case]
    Domain[Domain Rules]
    Repository[Repository]
    RedisPort[一時データ Port]
    PubSubPort[ジョブ発行 Port]
    External[外部サービス Client]
    PostgreSQL[(PostgreSQL)]
    Redis[(Redis)]
    PubSub[Google Cloud Pub/Sub]
    Line[LINE APIs]
    Routes[Google Routes API]

    Controller --> Auth
    Controller --> UseCase
    UseCase --> Domain
    UseCase --> Repository
    UseCase --> RedisPort
    UseCase --> PubSubPort
    UseCase --> External
    Repository --> PostgreSQL
    RedisPort --> Redis
    PubSubPort --> PubSub
    External --> Line
    External --> Routes
```

この構成は論理責務を示すものです。

実際のパッケージ名、クラス名、DI構成は実装時に確定します。

## 3. API共通仕様

### 3.1 通信・認証

- APIはHTTPSで提供します。
- APIの入出力形式はJSONを基本とします。
- 認証済みAPIではBearer形式のAccess Tokenを使用します。
- LINE WebhookはJWTではなく、LINE署名検証で正当性を確認します。
- 招待閲覧・受理、アカウント削除状態照会などの認証方法は各APIの詳細を確定する際に定めます。
- APIバージョニング方式、最大リクエストサイズ、時刻・タイムゾーン形式は未決です。

### 3.2 エラー応答

エラー応答はRFC 9457 Problem Detailsを基本とします。

サーバーで生成したリクエスト識別子は、レスポンス本文の`requestId`とレスポンスヘッダー`X-Request-ID`へ含めます。

```json
{
  "type": "about:blank",
  "title": "Request cannot be processed",
  "status": 409,
  "detail": "The requested operation conflicts with the current resource state.",
  "instance": "/home-notifications/example-id",
  "code": "RESOURCE_STATE_CONFLICT",
  "requestId": "example-request-id"
}
```

このJSONは形式例です。`type`、`code`、フィールド検証エラーの形式、公開可能な`detail`の範囲、HTTPステータスとの対応表はAPI仕様で確定します。

内部例外、SQL、トークン、外部サービスの秘密情報は応答に含めません。

### 3.3 ページング・絞り込み

- 一覧APIはカーソルページングを基本とします。
- 通知一覧では種類・重要度・既読状態による絞り込みを提供し、検索機能は設けません。
- カーソルの形式、最大ページサイズ、ソート順、カーソルの改ざん防止、無効カーソルの応答は未決です。
- 一覧結果は利用者の認可範囲内に限定します。

### 3.4 レート制限

開発中はレート制限を設けず、本番公開前に必須化します。

認証、帰宅連絡、招待発行、Webhook等の制御単位・上限値・共有NATや再試行の扱いは、負荷試験と脅威分析に基づいて決定します。
本番では制限超過時に429と`Retry-After`を返す方針です。

## 4. API詳細一覧

以下は基本設計のAPI候補をユースケースごとに整理したものです。パス候補を正式確定したものではありません。

HTTPメソッド、要求・応答スキーマ、ステータスコード、認可条件、冪等性の最終定義はAPI仕様書で行います。

| API候補 | 認証の基本方針 | 処理概要・注意点 |
|---|---|---|
| `POST /auth/line` | 未認証 | LINE認可コードを検証・交換し、アプリ用トークンを発行 |
| `POST /auth/refresh` | Refresh Token | Refresh Tokenをローテーションし、再利用を検知した場合は該当セッションを失効 |
| `POST /auth/logout` | Access Token | 現在の端末セッションを失効 |
| `POST /auth/logout-all` | Access Token | 利用者の全端末セッションを失効 |
| `GET /account` | Access Token | 認証中の利用者情報を返す |
| `DELETE /account` | Access Token | 削除要求を受け付け、セッションを失効させて非同期削除を開始 |
| `GET /account/deletion-status` | 短期確認トークン | 削除ジョブの状態を返す。トークンの詳細仕様は未決 |
| `GET /devices` | Access Token | 利用者の端末一覧を返す |
| `PATCH /devices/current` | Access Token | 現在端末の情報を更新する案。端末登録との責務が未決 |
| `DELETE /devices/{deviceId}` | Access Token | 所有者確認後に端末と関連セッションを失効 |
| `GET /recipients` | Access Token | 利用者の通知先一覧を返す |
| `POST /recipients/invitations` | Access Token | 24時間有効の一度限りの招待を作成 |
| `GET /recipients/invitations` | Access Token | 発行した招待の一覧を返す |
| `DELETE /recipients/invitations/{invitationId}` | Access Token | 招待を失効させる |
| `GET /invitations/{token}` | 未決 | 招待の有効性など、受理前に必要な情報を返す |
| `POST /invitations/{token}/accept` | LINE Login後の本人確認が必要 | 招待を一度だけ受理し、followイベントの到着順には依存させない |
| `DELETE /recipients/{recipientId}` | Access Token | 利用者との通知先関係を解除 |
| `GET /recipients/defaults` | Access Token | デフォルト宛先一覧を返す |
| `PUT /recipients/defaults` | Access Token | デフォルト宛先一覧を置き換える案。原子的更新の契約を定義 |
| `POST /home-notifications` | Access Token | 帰宅連絡を受付し、非同期送信を開始 |
| `GET /home-notifications/{sendId}` | Access Token | 所有者を確認し、短期送信状態を返す |
| `POST /home-notifications/{sendId}/ack` | Access Token | 所有者・状態を確認後、状態と一時データを削除 |
| 手動再送API | Access Token | 独立APIとする方針。パス・期限切れ応答等は未決 |
| `GET /notifications` | Access Token | 通知一覧。絞り込みとカーソルページング |
| `GET /notifications/unread-count` | Access Token | 未読件数を返す |
| `GET /notifications/{notificationId}` | Access Token | 所有者確認後に詳細を返し、自動既読にする |
| `POST /notifications/read-all` | Access Token | 利用者の通知を一括既読にする |
| `DELETE /notifications/{notificationId}` | Access Token | 利用者所有の通知を削除 |
| `DELETE /notifications` | Access Token | 削除対象範囲・一括削除の契約は未決 |
| `POST /webhooks/line` | LINE署名 | 生本文の署名検証後、重複排除してWebhookイベントを処理 |

### 4.1 帰宅連絡APIの論理入力

`POST /home-notifications`は、少なくとも以下の論理情報を必要とします。

JSONのフィールド名や必須条件は未確定です。

| 論理情報 | 方針 |
|---|---|
| メッセージ本文 | LINE通知本文として使用。一時データであり永続DBには保存しない |
| 通知先 | 明示された場合は指定先のみ。省略時はデフォルト宛先を利用 |
| 現在地 | 任意。位置共有無効時は含めない。GPS取得失敗時も位置情報なしで処理 |
| 自宅位置 | アプリから送信し、ルート計算に利用。一時データとしてのみ扱う |
| 位置共有設定 | 位置情報をLINEへ送るか判定するために使用 |
| クライアント冪等性キー | API受付の重複防止で必要かどうかは未決 |

受付時は利用者の通知先関係・有効状態・デフォルト設定を確認します。

通知先が未指定でデフォルト宛先も存在しない場合のHTTP応答は未決です。

### 4.2 帰宅連絡APIの論理出力

受付成功時は`sendId`と受付状態を返す想定です。送信状態照会では、送信全体の状態と通知先ごとの結果を返します。

本文、位置情報、LINE ID等の機密値は状態応答に含めません。

送信全体状態は受付、送信中、成功、失敗を基本とします。通知先単位の状態、部分成功の全体状態への集約、再送中の表示は未決です。

## 5. ドメイン状態と遷移

### 5.1 送信状態

基本設計で定めた送信全体の状態を以下に示します。

```mermaid
stateDiagram-v2
    [*] --> 受付
    受付 --> 送信中
    送信中 --> 成功
    送信中 --> 失敗
    成功 --> [*]
    失敗 --> [*]
```

状態は送信全体と通知先単位の双方で必要です。

次の詳細は未決であり、状態遷移表を実装前に確定します。

- 一部通知先だけ成功した場合の送信全体状態
- 一時エラーによる再送待ちを「送信中」に含めるか、独立状態にするか
- 結果不明のままRedisデータが消失した場合の状態
- 手動再送を元送信の子状態として保持するか、独立した`sendId`の関連として表現するか
- 送信状態と再送データのTTLの不整合を防止する方法

### 5.2 招待状態

招待は有効期限内かつ未受理の場合にのみ一度受理できるものとします。

発行、受理、失効、有効期限切れの内部状態名や競合時のDB制約はDB連携設計で決定します。
受理時の一度限りの保証は、アプリケーション上の事前確認だけでなく永続層の原子的な更新で担保します。

### 5.3 Refresh Token状態

Refresh Tokenは端末単位で管理します。更新時に旧Tokenを無効化し、新Tokenを発行します。

無効化済みTokenの再利用時には該当端末のセッションを失効させる方針です。
トークンの保存形式（ハッシュ化の有無）、ローテーションのトランザクション、同時refresh要求の扱いは認証詳細設計で確定します。

## 6. 帰宅連絡の非同期処理詳細

### 6.1 受付処理

1. JWTを検証し、利用者・端末セッションを特定します。
2. 入力形式・サイズ・座標範囲などの入力検証を行います。具体的な上限値は未決です。
3. 指定宛先または利用者のデフォルト宛先を解決し、利用者との関係および送信可能状態を検証します。
4. 現在地共有が指定されている場合、現在地を受け取ります。端末のGPS取得はアプリ側で送信時に一度だけ行い、最大10秒です。
5. 自宅位置と現在地が利用可能な場合にGoogle Routes APIへ4移動手段の所要時間を照会します。
6. 各候補の失敗を個別に扱い、成功候補の最短時間を選びます。同時間ならTRANSIT、DRIVE、BICYCLE、WALKの優先順です。
7. 到着予定時刻を5分単位に丸め、通知に含める内容を構成します。全候補失敗時は帰宅予定情報を付与しません。
8. 一意な`sendId`を生成し、送信データと必要な状態を暗号化してRedisに保存します。TTLは再送データ最大24時間、未ACK状態最大7日を基本とします。
9. Pub/Subへ送信ジョブを発行し、受付応答を返します。

Redis保存とPub/Sub発行は単一トランザクションではありません。

どちらか一方だけ成功した場合の回復・補償方法は未決であり、実装前にOutbox等を含めて決定する必要があります。
DBに送信本文を永続化しない制約があるため、通常のDB Outboxへ機密本文を保存する設計は採用できません。

### 6.2 送信Worker処理

1. Pub/Subメッセージから`sendId`等の非機密識別子を取得します。
2. Redisから対応する送信データを読み込みます。
3. データが存在しない場合は送信を行いません。メッセージのACK、NACK、DLQへの移動、利用者への状態反映は未決です。
4. 通知先ごとに処理状態を確認し、成功済みの宛先は再送しません。
5. LINE Retry-Keyを付与してLINE Messaging APIを呼び出します。
6. 応答を成功、一時失敗、恒久失敗、結果不明に分類し、宛先別の状態を更新します。
7. 一時失敗は最大3回まで1分間隔で再送します。初回送信を含めた試行上限は4回です。
8. 24時間を超えた結果不明は自動再送しません。
9. すべての宛先が終端状態になったら送信全体の状態を集約します。集約規則は未決です。

LINE Messaging APIの具体的なステータスコード分類、Retry-Keyの有効期間との対応、再送スケジューリング方式、Cloud Run終了時の処理継続方法は未確定です。

### 6.3 手動再送

手動再送は元送信から失敗した宛先のみを複製し、新しい`sendId`を発行します。

本文・現在地・帰宅予定は初回データを引き継ぎ、位置情報の再取得やRoutes APIの再呼び出しを行いません。

手動再送は元データがRedisに存在する最大24時間の範囲でのみ可能です。
ACK後は元状態・データを削除するため、ACK前に必要な手動再送を開始する運用です。

独立APIのパス、同一宛先への同時再送防止、元送信との関連付け、API受付の冪等性は未決です。

### 6.4 ACK・TTL削除

- ACKは認証済み利用者が自身の送信状態に対して実行できるものとします。
- ACKは繰り返し呼ばれても安全な処理（冪等）を目指します。
- ACK時に状態と再送データを削除します。
- 未ACK状態は最大7日でTTL削除します。
- 再送データは最大24時間でTTL削除します。

Redisの永続化・バックアップを行わないため、TTL到達前に状態が消失する可能性があります。

Redis障害後の状態照会結果やACK応答は未決です。

## 7. 外部サービス連携

### 7.1 LINE Login

バックエンドは認可コードをLINEのToken Endpointと交換し、受け取ったID Tokenについて署名、issuer、audience、期限、nonceを検証します。

Flutterがstate、nonce、PKCE関連値を管理する前提です。

バックエンドがID Tokenをどこから取得するか、PKCE verifierをどう渡すか、LINEのJWKS鍵ローテーションをどう扱うかは未決です。
認証情報や認可コードはログに出力しません。

### 7.2 LINE Messaging API

送信WorkerがLINE公式アカウントの資格情報をSecret Managerから取得し、通知先ごとに送信します。

資格情報はログ・Pub/Subメッセージ・DBへ含めません。

送信結果は再送判定に必要な最小情報（宛先識別子、結果分類、試行回数、Retry-Key参照等）として短期状態へ記録します。
具体的な状態データ構造とRetry-Keyの保存方法は未決です。

### 7.3 Google Routes API

出発地・目的地が利用可能な場合、TRANSIT、DRIVE、WALK、BICYCLEを照会します。

APIキーはSecret Manager等から取得し、クライアントへ露出させません。

リクエスト数、APIタイムアウト、応答欠損の扱い、課金上限・監視、位置情報の外部送信に関する利用者への説明は別途確定します。

### 7.4 LINE Webhook

1. HTTPヘッダーから署名を取得し、生のリクエスト本文に対する署名を検証します。
2. 署名不正の場合はイベントを処理しません。
3. 署名検証後、イベントIDを使って重複処理を抑止します。
4. イベント本文は保存せず、follow等の必要な業務処理を実行します。
5. イベントIDは30日保持します。

同一イベントIDの同時到着時に一度だけ副作用を発生させる方法は未決です。

処理成功・失敗時のHTTP応答とLINE再配信の関係、イベントIDが取得できないイベントの扱いも未決です。

### 7.5 Google Cloud KMS・Secret Manager

- Redisへ格納する再送データは、アプリケーション側で暗号化してから保存します。
- 鍵はKMSで管理し、90日ごとのローテーションを行う方針です。
- 暗号文には復号に必要な鍵バージョン識別子を関連付けます。
- 具体的な暗号方式・エンベロープ暗号の構成はセキュリティ詳細設計で確定します。
- 旧鍵は既存データの復号に必要な期間保持します。
- LINE、Routes API等の資格情報はSecret Managerで管理し、最小権限で実行サービスへ提供します。

## 8. データアクセス・トランザクション

### 8.1 Repositoryの責務

Repositoryは永続データの読み書き、所有者条件の適用、必要な一意性・競合制御を担います。
HTTP形式、LINE SDKの型、Pub/Subメッセージ形式をRepositoryの契約へ持ち込まない方針です。

正式なエンティティ、テーブル名、カラム、外部キー、インデックスはDB専用リポジトリで定義します。
バックエンドはそのスキーマに対応するRepository契約を持ちます。

### 8.2 トランザクション境界

- 招待受理は有効期限・未使用状態の確認と受理更新を原子的に行います。
- Refresh Token更新は旧Tokenの失効と新Token発行を原子的に扱います。
- デフォルト宛先の一括変更は、全件成功または全件失敗となる更新を基本案とします。
- アカウント削除受付時のセッション失効と削除ジョブ作成の原子性は要検討です。
- Webhook重複排除IDの記録と業務処理の原子性は要検討です。
- RedisとPub/Sub、PostgreSQLをまたぐ分散トランザクションは前提としません。部分成功時の補償方式を個別に定義します。

### 8.3 データ保持ジョブ

- アプリ内通知は作成から30日経過後に削除します。
- ログアウト済み端末情報は必要最小限とし、90日経過後の削除を想定します。
- WebhookイベントIDは30日保持します。
- 招待は発行から24時間で失効します。
- Redis再送データは最大24時間、未ACK状態は最大7日です。

DB上の削除実行方式、時刻基準、境界時刻、失敗時の再実行、監視は未確定です。

## 9. アプリ内通知

- 通知種別はログイン、不審ログイン、セキュリティ警告、アカウント関連を基本とします。
- 重要度は通常・重要・緊急です。
- 一覧は新しい順とし、カーソルページングを使用します。
- 種類・重要度・既読状態による絞り込みを行い、本文検索は行いません。
- 詳細取得時に既読へ更新します。GETの副作用を許容するキャッシュ制御、同時取得時の挙動はAPI仕様で定義します。
- 未読件数APIは利用者単位で集計します。
- 通知は30日後に削除します。
- 「すべて削除」APIの削除範囲、既読化と削除の競合、既読通知の一括更新仕様は未決です。

## 10. セキュリティ・監査

- JWTの検証では署名、期限、issuer、audience等を確認します。JWTアルゴリズム、鍵ローテーション、失効方式は認証詳細設計で確定します。
- Refresh Tokenは平文で永続化せず、漏えい時の影響を抑える保存方法を採用する方針です。具体方式は未決です。
- 利用者IDを全データアクセスに適用し、IDを知っているだけで他人のリソースへアクセスできないようにします。
- 招待トークン、削除確認トークン、Refresh Tokenはログへ出力しません。
- ログには本文、位置座標、自宅位置、LINEユーザーID、認証コード、アクセストークンを含めません。
- 操作監査で必要な場合も、操作種別・結果・リクエストIDなどに限定します。
- 個人情報の削除要求、利用者データの保持期間、ログの保持期間は未確定です。

## 11. テスト要件（未決）

テストの種類、対象範囲、実施環境、外部サービスのモック方針、CIで必須とするチェックは未決です。

本書ではテスト要件を定めず、開発・品質方針を検討する段階で別途整理します。

## 12. 運用・監視

監視対象候補は、APIエラー率・レイテンシ、DB接続、Redis可用性、Pub/Subの未処理・再配信・DLQ、LINE/Routes APIエラー、再送回数、KMS/Secret Managerアクセスエラーです。

ログとメトリクスに機密データを含めないことを前提とします。

アラート閾値、SLO、DLQ運用、障害時の利用者案内、手動再送・再処理の権限と手順は未確定です。

## 13. 未決事項・確定が必要な事項

1. APIバージョニング、日時形式、入力上限、具体的な要求・応答スキーマ。
2. 通知先の公開・招待受理フローにおける本人確認と認証方式。
3. 端末登録APIと現在端末の識別方式。
4. 手動再送API、元送信との関連、期限切れ・ACK後の応答。
5. 一部成功時の送信全体状態と通知先単位の状態遷移。
6. RedisとPub/Subの部分成功、データ消失、ACK/NACK/DLQ、利用者向け結果。
7. 送信状態の7日TTLと再送データの24時間TTLの整合性。
8. Webhook処理の重複排除、失敗応答、LINE再配信、DLQ・監視方針。
9. アカウント削除トークン、削除データ範囲、失敗時の再開・外部サービスとの関係解除。
10. LINE LoginのPKCE verifier受け渡し、ID Token交換・検証と鍵更新方式。
11. Redis暗号方式、KMSキー用途・ローテーション・旧鍵の保持期限。
12. Repository契約、トランザクション境界、DB/Redis/Pub/Sub間の整合性確保方法。
13. レート制限の制御単位・数値、監視閾値、運用手順。
14. RFC 9457のエラーコード体系、ページングカーソル形式、詳細GET自動既読のキャッシュ方針。
15. アカウント削除・通知削除・保持期限削除の実行方式と監査要件。
16. テスト要件、対象範囲、環境、CIで実行するチェック。

## 14. 関連文書

- [バックエンド基本設計](basic-design.md)
- [API概要](../api/api-overview.md)
- [認証・アカウントAPI詳細](../api/authentication/auth-line.md)
- [DB接続仕様](../database-integration/database-connection.md)
- [Repository設計](../database-integration/repository-design.md)
- [トランザクション設計](../database-integration/transaction-design.md)
- [Redis連携設計](../external-services/redis.md)
- [Pub/Sub連携設計](../external-services/pub-sub.md)
- [LINE Login連携設計](../external-services/line-login.md)
- [LINE Messaging API連携設計](../external-services/line-messaging-api.md)
- [Google Routes API連携設計](../external-services/google-routes-api.md)
- [認証セキュリティ設計](../security/authentication.md)
- [認可設計](../security/authorization.md)
- [データ保護設計](../security/data-protection.md)
- [脆弱性管理](../security/vulnerability-management.md)
- [アーキテクチャ決定記録](../decisions/architecture-decision-records.md)
- [リポジトリREADME](../../README.md)
