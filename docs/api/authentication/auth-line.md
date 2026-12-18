# POST /auth/line

## 概要

Flutterで取得したLINE認可コードを受け取り、認証セッションを開始します。

バックエンドは認可コードとPKCE verifierをLINEへ送信します。

続いて、ID Tokenの署名、issuer、audience、有効期限、nonceを検証します。

## 認証

認証不要です。

## リクエスト

`Content-Type: application/json`

```json
{
  "authorizationCode": "line_authorization_code",
  "redirectUri": "https://client.example.com/callback",
  "codeVerifier": "pkce_code_verifier",
  "state": "state_value",
  "nonce": "nonce_value"
}
```

| 項目 | 型 | 必須 | 内容 |
|---|---|---:|---|
| `authorizationCode` | string | はい | LINEから取得した認可コード |
| `redirectUri` | string | はい | LINE Loginで使用したリダイレクトURI |
| `codeVerifier` | string | はい | PKCE verifier |
| `state` | string | はい | コールバックの状態検証に使用する値 |
| `nonce` | string | はい | ID Token検証に使用するnonce |

認可コード、state、nonce、PKCE verifierはログへ出力しません。

## 成功レスポンス

ステータスコードは`200 OK`です。

```json
{
  "accessToken": "access_token",
  "refreshToken": "refresh_token",
  "expiresIn": 900,
  "tokenType": "Bearer"
}
```

| 項目 | 型 | 内容 |
|---|---|---|
| `accessToken` | string | API認証に使用するJWT |
| `refreshToken` | string | ローテーション可能なRefresh Token |
| `expiresIn` | number | Access Tokenの有効期限。基本値は900秒 |
| `tokenType` | string | `Bearer` |

## エラー

| ステータス | 状況 |
|---|---|
| 400 | リクエスト形式または必須項目が不正 |
| 401 | 認可コードまたはID Tokenの検証に失敗 |
| 429 | レート制限超過 |

すべてのエラー応答には、RFC 9457形式の`requestId`とレスポンスヘッダー`X-Request-ID`を含めます。

## 未決事項

- 認可コード交換時の`redirect_uri`の管理方法
- `state`のサーバー側保持と検証方式
- `nonce`のクライアント送信とサーバー検証方式
- PKCE verifierをクライアント本文で受け取る方式の安全性
- 認可コード交換時のリクエストフィールド名と必須項目
