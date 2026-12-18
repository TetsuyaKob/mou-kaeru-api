# 認証セキュリティ設計

## 1. 目的

本書では、LINE Loginによる本人認証と、アプリAPI向けJWTセッションのセキュリティ要件を定めます。

この設計は実装前の方針です。未決事項は解決するまで確定仕様として扱いません。

## 2. LINE Login

本人認証はLINE Loginを使用し、メールアドレス・パスワード認証は提供しません。

認可コード交換後に受け取るID Tokenの署名、issuer、audience、有効期限、nonceを検証します。

`state`はCSRF対策、nonceはID Tokenのリプレイ防止、PKCEは認可コード横取り対策として扱います。

値の生成・保管・検証主体と、Flutterからバックエンドへの受け渡し方式は[LINE Login連携設計](../external-services/line-login.md)の未決事項を解消してから実装します。

認可コード、ID Token、LINE Access Token、PKCE verifier、state、nonceをログ・分析データへ出力しません。

## 3. JWT Access Token

- Access Tokenは署名検証付きJWTとし、有効期間は15分を基本とします。
- APIは許可されたアルゴリズムのみ受け入れ、`iss`、`aud`、`exp`等を検証します。
- クライアントが指定したアルゴリズムや未検証クレームを認可判断に使用しません。
- JWTの秘密鍵・署名鍵をソースコード、コンテナイメージ、ログへ含めません。
- 利用者ID、セッションID等の必要最小限のクレームに限定し、個人情報や機密情報を載せません。

署名アルゴリズム、鍵管理方法、鍵識別子、ローテーション、緊急失効・denylist方式は未決です。

## 4. Refresh Tokenと端末セッション

- Refresh Tokenは端末単位で管理し、更新時にローテーションします。
- 最大有効期間は90日を基本とします。
- Refresh Tokenは平文でDBへ保存せず、漏えい時に再利用できない保存方式を採用します。
- 無効化済みTokenの再利用を検知した場合は、該当端末のセッションを失効させます。
- ログアウト、全端末ログアウト、端末削除、アカウント削除に応じたセッション失効を行います。

保存ハッシュ方式、トークンエントロピー、ローテーション競合、再利用検知後に失効する範囲は未決です。

## 5. シークレットと鍵

LINE LoginチャネルシークレットとJWT署名鍵は、目的に応じてSecret ManagerまたはKMSで管理します。

実行サービスには必要なシークレットへの最小権限を付与し、環境間で資格情報を共有しません。

シークレットをログ、例外、レスポンス、テレメトリへ出力しません。

## 6. 監視

ログイン失敗、Refresh Token再利用、認証鍵取得失敗、署名検証失敗の件数を、秘密情報を含めずに監視します。

アラート閾値、異常なログインの判定、利用者通知の条件は未決です。

## 7. 未決事項

1. state、nonce、PKCEの生成・検証・保存方式。
2. JWT署名アルゴリズム、鍵保管、ローテーション、緊急失効。
3. Refresh Tokenの形式、保存方式、有効期限延長の有無。
4. Refresh Token同時更新と再利用検知時の端末・全アカウント失効範囲。
5. Access Tokenをログアウト直後に失効させる必要性と実現方式。
6. 認証イベントの監査ログ保持期間と通知ルール。

## 8. 関連文書

- [LINE Login連携設計](../external-services/line-login.md)
- [認可設計](authorization.md)
- [データ保護設計](data-protection.md)
- [LINE認証API](../api/authentication/auth-line.md)
- [Refresh API](../api/authentication/auth-refresh.md)
