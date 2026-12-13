# OC_CHAT envelope contract v1

The relay-facing message format is versioned and opaque:

```json
{
  "version": 1,
  "id": "message-id",
  "sender": "sender-key-fingerprint",
  "recipient": "recipient-key-fingerprint",
  "createdAt": 1730899200000,
  "expiresAt": 1730899500000,
  "payload": "base64-encoded-e2e-ciphertext",
  "signature": "base64-encoded-signature"
}
```

The Android endpoint must produce and consume this exact shape when relay
transport is implemented. Existing direct-P2P `ChatProtocol` messages are not
yet claimed to be relay-compatible; migration requires cross-endpoint test
vectors for canonical signing, RSA/AES parameters and key discovery.
