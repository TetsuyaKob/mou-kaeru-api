# LINE Login連携設計

## 1. 目的と位置付け

本書では、LINE Loginによる利用者認証と、バックエンドが発行するアプリ用JWTセッションの連携方針を定めます。

LINE Loginの認証結果を検証することと、アプリ用APIの認証セッションを管理することを分離します。

## 2. 認証フロー

1. FlutterアプリがLINE Loginを開始します。
2. LINEから認可コードを受け取ります。
3. アプリが認可コード、リダイレクトURI、PKCE verifier、および検証に必要な値をバックエンドへ送ります。
4. バックエンドがLINE Token Endpointで認可コードを交換します。
5. バックエンドがID Tokenの署名、issuer、audience、有効期限、nonceを検証します。
6. 検証後、LINE主体とアプリ利用者を対応付け、Access TokenとRefresh Tokenを発行します。

詳細は[LINE Login API](../api/authentication/auth-line.md)を参照してください。

メールアドレス・パスワード認証は採用しません。

## 3. 検証要件

- ID Tokenは許可された署名方式とLINEが公開する鍵を用いて検証します。
- `iss`、`aud`、`exp`、必要な場合の`iat`、`nonce`を検証します。
- `aud`は対象LINE Loginチャネルに一致させます。
- `nonce`は認証要求と結果を結び付け、リプレイを防止する用途で検証します。
- Token Endpointの応答、認可コード、ID Token、Access Tokenをログへ出力しません。
- JWKSは安全に取得・キャッシュし、鍵更新時に新しい鍵を取得できるようにします。

許可する署名アルゴリズム、JWKSのキャッシュ期間、取得障害時の挙動は実装前に確定します。

## 4. stateとPKCE

`state`は認証要求とコールバックを結び付け、CSRFを防止するために必要です。

PKCEは認可コードの横取りによる不正利用を抑止するために使用します。

現在のAPI案ではアプリから`state`、`nonce`、`codeVerifier`をバックエンドへ渡します。

ただし、クライアントが送った値をバックエンドがそのまま信頼するだけでは、認証要求時の値との照合になりません。

値をどこで生成・保持・検証するか、アプリの安全な保存方法、バックエンドAPIとの結び付け方は未決です。

実装前に、モバイルアプリのLINE Loginフローに沿って脅威分析し、クライアントとサーバー双方の検証責務を確定します。

## 5. アプリ用トークン

- Access TokenはJWTとし、有効期間は15分を基本とします。
- Refresh Tokenは端末単位で管理し、更新時にローテーションします。
- Refresh Tokenの最大有効期間は90日を基本とします。
- 無効化済みRefresh Tokenの再利用を検知した場合は、該当端末のセッションを失効させます。
- ログアウト・端末削除・アカウント削除では、該当するRefresh Tokenを失効させます。

JWTのクレーム、署名アルゴリズム、鍵保管・ローテーション、Access Tokenの即時失効要否は未決です。

Refresh Tokenの保存方式と同時更新時の扱いは[認証セキュリティ設計](../security/authentication.md)に従います。

## 6. エラーと障害

LINE Token EndpointやJWKSの一時障害時はログインを成功扱いにせず、機密情報を含まないエラー応答を返します。

外部サービス障害をクライアントへどのHTTPステータスで表すか、タイムアウトと再試行の値は未決です。

## 7. 未決事項

1. state、nonce、PKCE verifierの生成・保持・照合主体とAPI契約。
2. LINE Loginのチャネル・リダイレクトURIの環境分離。
3. ID Tokenの許可アルゴリズムとJWKS更新・キャッシュ方針。
4. LINE主体とアプリ利用者の新規作成・既存アカウント照合ルール。
5. JWTのクレーム、署名方式、鍵ローテーション・失効方式。
6. LINE認証サービス停止時のタイムアウト、応答、運用通知。

## 8. 関連文書

- [認証・アカウントAPI概要](../api/api-overview.md)
- [LINE Login API](../api/authentication/auth-line.md)
- [認証セキュリティ設計](../security/authentication.md)
- [認可設計](../security/authorization.md)
- [データ保護設計](../security/data-protection.md)
