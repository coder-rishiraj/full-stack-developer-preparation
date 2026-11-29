---
summary: Transport Layer Security (TLS) turns an untrusted network connection into a private, tamper-evident channel to a verified server. You will learn what TLS guarantees, how the TLS 1.3 handshake establishes keys in one round trip, how certificates prove identity, and how production systems run HTTPS, mutual TLS, termination and certificate operations.
difficulty: intermediate
minutes: 75
objectives:
  - Explain the three guarantees TLS provides and what it does not protect
  - Trace the TLS 1.3 handshake message by message, including where keys come from and when application data can flow
  - Validate a certificate chain step by step and diagnose expired, mismatched and incomplete-chain errors
  - Compare session resumption, 0-RTT, mutual TLS and the termination options, and choose among them for a given system
  - Plan certificate rotation and revocation so that certificates never cause an outage
---

## Introduction

When your service calls `https://payments.example.com`, the bytes cross networks you do not control: a Wi-Fi access point, an ISP, several transit providers, a cloud provider's fabric. Any of them could read the bytes, change them, or pretend to be the payments service. Plain TCP offers no defence against any of this; it only delivers bytes in order.

**Transport Layer Security (TLS)** is the protocol that fixes this. Running on top of a reliable transport, it gives the two endpoints three properties:

- **Confidentiality** — observers on the path see only ciphertext.
- **Integrity** — any modification of the data in transit is detected, and the connection is torn down.
- **Authentication** — the client verifies that it is talking to the server that owns the name it asked for (and, optionally, the server verifies the client).

TLS is the successor to Secure Sockets Layer (SSL); every SSL version and TLS 1.0 and 1.1 are deprecated and insecure, so in practice "SSL" today means TLS 1.2 or 1.3. TLS secures HTTPS, but also gRPC, database connections (PostgreSQL, MySQL), message brokers, SMTP between mail servers, and, embedded inside QUIC, HTTP/3. A backend engineer configures it, debugs it, and gets paged when a certificate expires — so this lesson goes beyond the handshake diagram to the operational side.

## Before you start

- **TCP** — connection setup and what a round trip costs. See [[c4-tcp]] and [[c4-tcp-handshake]].
- **HTTP basics** — requests, responses and headers. See [[c4-http]].
- **DNS** — how a client gets the server's address before connecting, and why that step is outside TLS. See [[c4-dns]].

You do not need prior cryptography. The lesson explains the four building blocks it uses — symmetric encryption, key exchange, signatures and hashes — in terms of what they *do*.

## The intuition

Imagine sending letters through a postal system where any clerk can open them. You and a stranger need to agree on a secret code without the clerks learning it, and you need to be sure the stranger is really the bank and not a clerk pretending to be one.

Two tools solve it. The first is a mathematical trick, **key exchange**: each side picks a private random number and publishes a value derived from it; each side combines its own private number with the other's public value, and both arrive at the same secret, while the clerks, who saw only the public values, cannot compute it. The second is a **certificate**: a document, signed by an authority you already trust, saying "this public key belongs to `bank.example`". The bank proves it holds the matching private key by signing the conversation so far. Once both tools have done their job, all further letters are encrypted with a fast symmetric cipher under the shared secret.

The analogy has a limit: real key exchange does not involve a code book, and a certificate proves control of a *name*, not that the business behind it is honest. That second point comes back several times.

## The building blocks

TLS combines four kinds of cryptography, each doing one job.

| Tool | What it does | TLS 1.3 examples |
|---|---|---|
| Symmetric AEAD cipher | Encrypts and authenticates bulk data with a shared key; fast | AES-GCM, ChaCha20-Poly1305 |
| Key exchange | Two parties derive a shared secret over a public channel | Elliptic-curve Diffie-Hellman (ECDHE) over X25519 or P-256, hybrid post-quantum groups |
| Digital signature | Proves possession of a private key; anyone with the public key can verify | ECDSA, RSA-PSS, Ed25519 |
| Hash / key derivation | Fingerprints data and expands one secret into many keys | SHA-256, SHA-384, HKDF |

Public-key operations (key exchange and signatures) are slow, so TLS uses them only during the **handshake**, to agree on keys and authenticate. Everything afterwards uses the symmetric cipher, which modern CPUs run at gigabytes per second. This split is the reason TLS's cost is concentrated in connection setup — and why connection reuse matters so much for performance.

## HTTPS {#c4-https}

**HTTPS** is HTTP sent inside a TLS connection. The HTTP requests and responses are exactly the same messages as in plain HTTP; the difference is that they travel as encrypted TLS records, after the client has verified the server's certificate. The default port is 443, and the `https://` scheme tells the client to use TLS and to check that the certificate matches the host name in the URL.

A new HTTPS request over HTTP/1.1 or HTTP/2 goes through these steps:

1. Resolve the host name with DNS (outside TLS, see [[c4-dns]]).
2. Open a TCP connection to port 443 — one round trip.
3. Run the TLS handshake, sending the host name in the Server Name Indication extension and the supported HTTP versions in ALPN — one more round trip with TLS 1.3.
4. Send the HTTP request and receive the response inside encrypted records.
5. Keep the connection open and reuse it for later requests (keep-alive, pooling), so steps 1–3 are not repeated.

HTTP/3 replaces TCP with QUIC, which builds the TLS 1.3 handshake into its own, combining steps 2 and 3 into one round trip ([[c4-http3]]).

**What HTTPS protects and what it reveals.** It encrypts the method, the full path and query string, all headers including cookies and `Authorization`, and the body. It does not hide the server's IP address, the approximate size and timing of traffic, the fact that you looked up the host name in DNS (unless DNS is encrypted), or, in most deployments, the host name itself, which travels in clear text in the TLS ClientHello unless Encrypted Client Hello is used (see [[c4-sni-alpn]]). So a network observer knows you visited `bank.example`, but not which pages or what you sent. This is why secrets must never go in URLs for any *other* reason — they end up in server logs, browser history and `Referer` headers — but HTTPS does protect them on the wire.

**What HTTPS proves.** A valid certificate proves the server controls the domain name. It does not prove the site is honest, safe or a legitimate business: phishing sites routinely have valid certificates, because obtaining one for a domain you own is free and automated. And HTTPS authenticates only the *server*. Your API still needs to authenticate and authorise the client with tokens, sessions or mutual TLS ([[c4-authentication-authorization]]).

**Making browsers always use HTTPS.** If a site accepts plain HTTP and redirects to HTTPS, the first request is still sent in plain text, and an attacker on the network can intercept it and keep the victim on HTTP while proxying to the real site — an **SSL-stripping** attack. The defence is **HTTP Strict Transport Security (HSTS)**: the server sends a response header such as

```http
Strict-Transport-Security: max-age=31536000; includeSubDomains; preload
```

over HTTPS, and the browser then refuses to use plain HTTP for that host (and, with `includeSubDomains`, every subdomain) for the given number of seconds — one year here — upgrading `http://` links internally before any packet is sent and refusing to let users click through certificate errors. The very first visit is still exposed, which the **preload list** closes: domains that meet its requirements and send `preload` can be submitted for inclusion in a list built into browsers. Preloading is hard to undo, so enable `includeSubDomains` only once every subdomain serves HTTPS.

Several browser features depend on HTTPS. Cookies with the `Secure` attribute are sent only over HTTPS ([[c4-secure-httponly-samesite]]); an HTTPS page that loads scripts or other active content over HTTP has them blocked as **mixed content**; and powerful APIs such as service workers, geolocation and the camera require a **secure context**. In local development, `http://localhost` counts as a secure context, and tools such as `mkcert` create a locally trusted certificate when you need real HTTPS.

From Java, `HttpClient` uses HTTPS whenever the URI says `https`, validating the certificate chain against the JDK's default trust store and checking the host name:

```java title="HttpsCall.java (needs network access; not run here)"
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

public class HttpsCall {
    public static void main(String[] args) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://example.com/")).build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        System.out.println(res.version() + " " + res.statusCode());
    }
}
```

If the certificate is expired, issued for another name, or does not chain to a trusted root, `send` throws an `SSLHandshakeException` before any HTTP is sent. The fix is never to install a trust-everything `TrustManager`; it is to correct the certificate or add the right CA to a trust store.

## TLS 1.3 handshake {#c4-tls13-handshake}

The **TLS 1.3 handshake** is the opening exchange in which client and server agree on a protocol version and cipher, derive shared keys, and authenticate the server, all in one round trip. Defined in RFC 8446 (2018), it replaced TLS 1.2's two-round-trip handshake and removed every legacy option that had led to attacks.

```mermaid title="TLS 1.3 full handshake"
sequenceDiagram
  participant C as Client
  participant S as Server
  C->>S: ClientHello (versions, cipher suites, key_share, SNI, ALPN)
  S->>C: ServerHello (chosen suite, key_share)
  Note over C,S: Both derive handshake keys; everything below is encrypted
  S->>C: EncryptedExtensions (ALPN result)
  S->>C: Certificate, CertificateVerify, Finished
  C->>S: Finished
  C->>S: Application data (HTTP request)
  S->>C: Application data (HTTP response)
```

Message by message:

**ClientHello.** The client sends a random value, the versions it supports (`supported_versions`), its cipher suites, the signature algorithms it accepts, and — the key change from TLS 1.2 — a **`key_share`**: an ephemeral public key for one or more key-exchange groups it guesses the server supports, typically X25519. It also includes the **SNI** host name and the **ALPN** protocol list.

**ServerHello.** The server picks the version, cipher suite and one of the client's groups, and returns its own ephemeral `key_share`. At this point both sides can run the key exchange and compute the same shared secret. TLS feeds that secret through **HKDF** in a fixed **key schedule** to derive separate *handshake* traffic keys for each direction.

**Encrypted server flight.** Everything after ServerHello is encrypted with the handshake keys, which in TLS 1.2 it was not. The server sends **EncryptedExtensions** (including the chosen ALPN protocol), its **Certificate** chain, **CertificateVerify** — a signature, with the certificate's private key, over a hash of every handshake message so far — and **Finished**, a Message Authentication Code (MAC) over the whole transcript.

**Client verification and Finished.** The client validates the certificate chain and host name ([[c4-certificates-pki]]), checks the CertificateVerify signature with the certificate's public key — proving the server holds the private key *and* saw this exact handshake — and checks Finished. It then sends its own Finished. Both sides switch to *application* traffic keys, also derived from the key schedule.

**Why one round trip is enough.** In TLS 1.2 the client first learned what the server supported and only then sent key material, which cost a second round trip. TLS 1.3 sends a key share speculatively in the first message, so key exchange completes as soon as the server replies. The client can send its HTTP request right after its Finished — one round trip after it started. On a new HTTPS connection over TCP, that is one round trip for TCP plus one for TLS before the request leaves; on a 100 ms path, roughly 200 ms before the first request byte is sent. If the server supports none of the client's guessed groups, it replies with a **HelloRetryRequest** naming one it does support, and the client tries again, at the cost of an extra round trip.

**Why every message is in the transcript.** An attacker in the middle might try to strip the strongest options from ClientHello so the endpoints negotiate something weaker — a **downgrade attack**. Because CertificateVerify and both Finished messages cover the hash of the full transcript, any modified message makes them fail. TLS 1.3 also places a marker in the server's random value when it negotiates an older version, so a TLS 1.3 client notices if it has been pushed down to TLS 1.2.

**What TLS 1.3 removed:** RSA key transport (no forward secrecy), static Diffie-Hellman, CBC-mode and RC4 ciphers, compression (the CRIME attack), renegotiation, and custom DH groups. Only five cipher suites remain, of which three are commonly enabled — `TLS_AES_128_GCM_SHA256`, `TLS_AES_256_GCM_SHA384` and `TLS_CHACHA20_POLY1305_SHA256` — and the suite now names only the AEAD and hash; key exchange and signature algorithms are negotiated separately. Recent browsers and libraries also offer hybrid key-exchange groups that combine X25519 with the post-quantum ML-KEM algorithm, protecting today's traffic against a future quantum computer; they slot into the same `key_share` mechanism.

You can see what your JVM offers by default:

```java title="TlsDefaults.java"
import java.util.Arrays;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

public class TlsDefaults {
    public static void main(String[] args) throws Exception {
        SSLParameters p = SSLContext.getDefault().getDefaultSSLParameters();
        System.out.println("protocols: " + Arrays.toString(p.getProtocols()));
        System.out.println("first suites:");
        Arrays.stream(p.getCipherSuites()).limit(3).forEach(s -> System.out.println("  " + s));
        System.out.println("endpoint identification: " + p.getEndpointIdentificationAlgorithm());
    }
}
```

```output
protocols: [TLSv1.3, TLSv1.2]
first suites:
  TLS_AES_256_GCM_SHA384
  TLS_AES_128_GCM_SHA256
  TLS_CHACHA20_POLY1305_SHA256
endpoint identification: null
```

This output is from OpenJDK 17 and 26; other vendors' builds may order suites differently. TLS 1.0 and 1.1 are absent because the JDK disables them by default. The last line is a trap worth knowing: a raw `SSLSocket` or `SSLEngine` from the default context validates the certificate chain but **does not check the host name** unless you set the endpoint identification algorithm to `"HTTPS"`. `HttpClient` and `HttpsURLConnection` set it for you; hand-written socket code must do it explicitly, or any valid certificate for any domain would be accepted.

## Certificates, PKI & chain validation {#c4-certificates-pki}

A **certificate** is a signed statement binding a public key to an identity, usually one or more domain names. The **Public Key Infrastructure (PKI)** is the system of certificate authorities, policies and trust stores that decides whose signatures to believe. **Chain validation** is the procedure a client runs to decide whether a presented certificate is trustworthy for the name it wants.

TLS certificates use the **X.509** format. The fields that matter most:

- **Subject Alternative Name (SAN)** — the DNS names (or IP addresses) the certificate is valid for, such as `example.com` and `*.example.com`. Clients match the host name against the SAN only; the older Common Name field is ignored for this purpose by modern clients. A wildcard covers exactly one label: `*.example.com` matches `api.example.com` but not `example.com` or `a.b.example.com`.
- **Validity period** — `notBefore` and `notAfter`.
- **Subject public key** — the key that CertificateVerify signatures are checked against.
- **Issuer** and **signature** — who vouches for this certificate.
- **Key usage**, **extended key usage** (server auth, client auth) and **basic constraints** (whether this certificate may itself issue certificates).

Certificates form a **chain**. A **root CA** certificate is self-signed and shipped in a trust store — the operating system's, the browser's, or the JDK's `cacerts`. Roots are kept offline; they sign **intermediate CA** certificates, which sign the **leaf** (end-entity) certificates for servers. During the handshake the server sends its leaf and the intermediates; the client already has the root.

```mermaid title="A certificate chain"
flowchart LR
  L["Leaf: api.example.com (signed by Intermediate)"] --> I["Intermediate CA (signed by Root)"]
  I --> R["Root CA (self-signed, in trust store)"]
```

To validate, the client:

1. **Builds a path** from the leaf through the supplied intermediates to a root in its trust store.
2. **Verifies each signature** with the issuer's public key.
3. **Checks validity dates** on every certificate against the current time.
4. **Checks constraints**: intermediates must be CA certificates allowed to issue; the leaf must allow server authentication.
5. **Matches the host name** against the leaf's SAN entries.
6. **Checks revocation status** according to its policy (see [[c4-cert-operations]]).
7. Browsers also require **Certificate Transparency** proof: signed timestamps showing the certificate was logged in public, append-only CT logs. Anyone can monitor those logs for certificates issued for their domains, which makes mis-issuance visible.

Each step maps to an error you will see in practice. An expired leaf fails step 3; a certificate for `www.example.com` used on `example.com` fails step 5; and a server that sends only its leaf fails step 1 for clients that do not happen to have the intermediate cached. That last one is notorious because it "works on my machine": desktop browsers often fill in missing intermediates from cache or download them, while Java, `curl`, mobile apps and older Android devices fail. Always configure the **full chain** (leaf plus intermediates, but not the root) on the server.

**How CAs decide to issue.** For a **Domain Validated (DV)** certificate, the CA checks that the requester controls the domain — by fetching a token from `http://domain/.well-known/acme-challenge/`, finding a `TXT` record in DNS, or a TLS-ALPN challenge. The **ACME** protocol (RFC 8555), popularised by Let's Encrypt, automates this completely. **Organization Validated (OV)** and **Extended Validation (EV)** certificates add checks on the legal entity, but browsers no longer display EV differently, and the encryption is identical. A `CAA` DNS record restricts which CAs may issue for your domain.

Validity periods are getting shorter by industry agreement. Publicly trusted certificates were capped at 398 days for several years; a CA/Browser Forum decision in 2025 lowers the maximum in steps — 200 days from March 2026, 100 days from March 2027, and 47 days from March 2029. Short lifetimes limit the damage of a stolen key and make manual renewal impractical, which is the point: automate it.

**Private PKI** is common inside companies. An internal CA (HashiCorp Vault, AWS Private CA, a service mesh's built-in CA) issues certificates for internal services and for mutual TLS, and clients trust it by adding its root to their trust store. In Java that means a custom trust store loaded into an `SSLContext`, or a Spring Boot SSL bundle ([[c6-http2-ssl-bundles]]). **Certificate pinning** — hard-coding a specific certificate or key in a client — adds protection against rogue CAs but turns every rotation into a potential outage, so it has fallen out of favour outside tightly controlled mobile apps.

## SNI & ALPN {#c4-sni-alpn}

**Server Name Indication (SNI)** and **Application-Layer Protocol Negotiation (ALPN)** are two TLS extensions in the ClientHello. SNI tells the server which host name the client wants, so one IP address can serve many sites with different certificates. ALPN lets client and server agree, inside the handshake, on which application protocol will run over the connection, such as HTTP/2 or HTTP/1.1.

**Why SNI is needed.** The server must send its certificate before any HTTP request — and therefore before it sees a `Host` header. If one IP address hosts `shop.example` and `blog.example` with different certificates, the server cannot know which to present. SNI solves it by putting the host name in the ClientHello:

```text
ClientHello
  server_name: shop.example
  application_layer_protocol_negotiation: h2, http/1.1
```

The server (or load balancer) selects the certificate — and often the backend — based on that name. SNI is what makes shared hosting, CDNs and cloud load balancers economical, since thousands of domains can share addresses. Every modern client sends it; a client that does not will get the server's default certificate and a host-name mismatch. A TCP-level proxy can also read SNI without decrypting anything and route the connection by host name, which is how **TLS passthrough** routing works ([[c4-tls-termination]]).

**SNI's privacy cost.** The ClientHello is sent before any keys exist, so SNI is plain text: anyone on the path can see which site you are connecting to, and some networks use it to filter or block. **Encrypted Client Hello (ECH)** fixes this by encrypting the sensitive inner ClientHello, including the real SNI, with a public key the client fetched from the server's DNS `HTTPS` record ([[c4-svcb-https-records]]); the visible outer ClientHello names only a shared front-end such as the CDN. ECH is deployed by some browsers and CDNs but is not yet universal, so assume SNI is visible.

**Why ALPN is needed.** HTTP/1.1 and HTTP/2 both run on port 443, but they speak different wire formats. Without negotiation, the client would have to try one and fall back. With ALPN the client lists the protocols it supports in preference order, the server picks one, and returns it in EncryptedExtensions. When the handshake completes, both sides already know to speak `h2`, at no extra round trip. The standard identifiers include `http/1.1`, `h2` (HTTP/2 over TLS) and `h3` (HTTP/3, used in QUIC and advertised in DNS and `Alt-Svc`). gRPC requires `h2`, so a load balancer that does not negotiate `h2` through ALPN breaks gRPC clients even though plain HTTPS works ([[c4-grpc]]).

In Java you rarely touch ALPN directly: `HttpClient` offers `h2` and `http/1.1` and uses whatever the server chooses (`res.version()` in the earlier example reports it). With raw `SSLParameters` you can set `setApplicationProtocols(new String[]{"h2", "http/1.1"})` and read the result from `SSLSocket.getApplicationProtocol()` after the handshake.

## Forward secrecy & AEAD {#c4-forward-secrecy}

**Forward secrecy** (often called perfect forward secrecy) means that stealing a server's long-term private key later does not let an attacker decrypt traffic recorded earlier. **Authenticated Encryption with Associated Data (AEAD)** is the kind of cipher TLS 1.3 uses for all record encryption: one operation that both encrypts and authenticates, so tampering is always detected. Together they define what modern TLS protects even after something goes wrong.

**The problem forward secrecy solves.** In the old TLS RSA key exchange, the client encrypted the session secret with the server's certificate public key. Anyone who recorded the traffic and later obtained the server's private key — from a breach, a court order, or a misconfigured backup — could decrypt every recorded session, going back years. With **ephemeral** Diffie-Hellman (ECDHE), each connection generates fresh key pairs that are discarded after the handshake. The certificate key is used only to *sign*, proving identity; it never protects the session secret. Stealing it later lets an attacker impersonate the server in the future, but the past sessions' secrets were never derivable from it.

This program shows the property with Java's built-in X25519 support:

```java title="KeyAgreementDemo.java"
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.util.Arrays;
import javax.crypto.KeyAgreement;

public class KeyAgreementDemo {
    static byte[] sharedSecret(KeyPair mine, PublicKey theirs) throws Exception {
        KeyAgreement ka = KeyAgreement.getInstance("X25519");
        ka.init(mine.getPrivate());
        ka.doPhase(theirs, true);
        return ka.generateSecret();
    }

    public static void main(String[] args) throws Exception {
        KeyPairGenerator gen = KeyPairGenerator.getInstance("X25519");
        // Fresh (ephemeral) key pairs, as in a TLS 1.3 key_share.
        KeyPair client = gen.generateKeyPair();
        KeyPair server = gen.generateKeyPair();

        // Only the public halves cross the network.
        byte[] clientSide = sharedSecret(client, server.getPublic());
        byte[] serverSide = sharedSecret(server, client.getPublic());

        System.out.println("secret length: " + clientSide.length + " bytes");
        System.out.println("both sides agree: " + Arrays.equals(clientSide, serverSide));

        KeyPair nextClient = gen.generateKeyPair();
        byte[] nextSecret = sharedSecret(nextClient, server.getPublic());
        System.out.println("new connection, same secret: "
                + Arrays.equals(clientSide, nextSecret));
    }
}
```

```output
secret length: 32 bytes
both sides agree: true
new connection, same secret: false
```

Each side combines its own private key with the other's public key, and both get the same 32-byte secret; an observer with both public keys cannot. A new connection with a fresh client key gives a different secret. (Real TLS also generates a fresh server key share per connection; reusing the server pair here only shows that the client's fresh key alone changes the result.) Once both sides delete the private keys, nothing that persists can recreate the secret. TLS 1.3 *requires* (EC)DHE for full handshakes, so every TLS 1.3 connection has forward secrecy; in TLS 1.2 it depends on choosing ECDHE suites.

Forward secrecy has a practical consequence for operations: a network capture plus the server's private key is no longer enough to decrypt traffic in Wireshark. Debugging tools instead export per-session secrets — browsers and `curl` write them to the file named by the `SSLKEYLOGFILE` environment variable — which must never be enabled in production. Corporate middleboxes that "inspect" TLS have to act as a full man-in-the-middle with their own trusted CA rather than passively decrypting.

**AEAD.** Older TLS combined a cipher (such as AES-CBC) with a separate MAC, and the order and padding details led to attacks such as Lucky Thirteen and POODLE. AEAD ciphers perform encryption and authentication as one defined construction. Each record is sealed with the traffic key and a **nonce** (number used once) derived from a per-record sequence number; output is ciphertext plus a 16-byte **authentication tag**. "Associated data" is information authenticated but not encrypted — in TLS, the record header. On decryption, any change to ciphertext, tag or associated data makes verification fail, and the receiver discards the record and closes the connection.

```java title="AeadDemo.java"
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class AeadDemo {
    public static void main(String[] args) throws Exception {
        KeyGenerator kg = KeyGenerator.getInstance("AES");
        kg.init(128);
        SecretKey key = kg.generateKey();
        byte[] nonce = new byte[12];             // must never repeat for one key
        new SecureRandom().nextBytes(nonce);
        byte[] header = "record-header".getBytes(StandardCharsets.UTF_8);
        byte[] plain = "GET /account HTTP/1.1".getBytes(StandardCharsets.UTF_8);

        Cipher enc = Cipher.getInstance("AES/GCM/NoPadding");
        enc.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        enc.updateAAD(header);                   // authenticated, not encrypted
        byte[] sealed = enc.doFinal(plain);
        System.out.println("plaintext " + plain.length + " bytes -> sealed "
                + sealed.length + " bytes (16-byte tag)");

        System.out.println("intact: " + open(key, nonce, header, sealed));

        sealed[3] ^= 0x01;                       // attacker flips one bit
        System.out.println("tampered: " + open(key, nonce, header, sealed));
    }

    static String open(SecretKey key, byte[] nonce, byte[] header, byte[] sealed)
            throws Exception {
        Cipher dec = Cipher.getInstance("AES/GCM/NoPadding");
        dec.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, nonce));
        dec.updateAAD(header);
        try {
            return new String(dec.doFinal(sealed), StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            return "rejected (" + e.getClass().getSimpleName() + ")";
        }
    }
}
```

```output
plaintext 21 bytes -> sealed 37 bytes (16-byte tag)
intact: GET /account HTTP/1.1
tampered: rejected (AEADBadTagException)
```

The 21-byte request becomes 37 bytes: GCM is a stream-like mode, so the ciphertext is the same length as the plaintext, plus the tag. Flipping one bit makes decryption refuse to return *anything* — there is no partially decrypted, silently corrupted output for an attacker to exploit. The nonce comment matters: reusing a nonce with the same AES-GCM key breaks both confidentiality and authentication, which is why TLS derives nonces from record sequence numbers instead of leaving them to chance. AES-GCM is fastest on CPUs with AES hardware instructions; ChaCha20-Poly1305 is fast in software and preferred on devices without them.

## Session resumption & replay-safe 0-RTT {#c4-tls-resumption}

**Session resumption** lets a client that has connected to a server before skip the certificate exchange on its next connection, using a secret remembered from last time. **0-RTT** (zero round-trip time) goes further and lets the client send application data in its very first flight — at the cost that this early data can be replayed by an attacker, so it is only safe for requests that can be repeated without harm.

**How resumption works in TLS 1.3.** After a full handshake, the server sends one or more **NewSessionTicket** messages over the encrypted connection. Each ticket carries an identifier (typically the session state encrypted under a key only the server knows, so the server need not store anything) and lets both sides derive a **pre-shared key (PSK)** from the session's secrets. On the next connection, the client includes the ticket in its ClientHello. If the server accepts it, the handshake skips Certificate and CertificateVerify: the PSK proves both sides are the same parties as before. In the normal **PSK with (EC)DHE** mode, the client still sends a `key_share`, so the new connection gets fresh keys and forward secrecy; resumption saves the certificate transfer and signature work, not the round trip. Tickets have a lifetime (at most seven days in TLS 1.3) and well-behaved clients use each ticket only once.

For operators, the **ticket encryption key** is sensitive: whoever holds it can decrypt every ticket and derive the PSKs. Behind a load balancer with many servers, all servers need the same ticket key for resumption to work across them, and that key should be rotated frequently (hours to a day) and kept in memory rather than on disk.

**0-RTT early data.** With a PSK in hand, the client can also encrypt application data under a key derived from the PSK alone, and send it immediately after the ClientHello, before any reply. On a 100 ms path, an HTTPS request on resumed QUIC can therefore arrive in the first packet.

The catch is that early data is not protected against **replay**. Its keys depend only on the PSK and the ClientHello, not on anything fresh from the server, so an attacker who records a ClientHello with early data can resend it — to the same server later, or to another server in the cluster that shares the ticket key — and the server will decrypt and process the same request again. Early data also lacks forward secrecy with respect to the ticket key. If the request was `POST /transfer?amount=500`, a replay sends money twice.

The defences work in layers:

- **Only allow idempotent, safe requests as early data.** A `GET` for a public page is harmless to repeat; a `POST` that changes state is not ([[c4-method-properties]]). Many servers and CDNs accept 0-RTT only for `GET`/`HEAD` without query parameters that cause effects, or disable it.
- **Server-side anti-replay.** RFC 8446 describes single-use tickets and recording ClientHellos within a time window, but these are hard to make perfect across a distributed fleet, so they reduce rather than eliminate the risk.
- **Tell the application.** A TLS-terminating proxy that forwards early data can add the `Early-Data: 1` header (RFC 8470); the application can then reject risky requests with status **425 Too Early**, and the client retries after the full handshake.

The rule of thumb: resumption is almost always worth enabling; 0-RTT is worth enabling only for safe, idempotent requests, with the application able to reject anything else.

## Mutual TLS {#c4-mtls}

**Mutual TLS (mTLS)** is TLS in which the client also presents a certificate and proves it holds the private key, so *both* sides are authenticated by the handshake. It is the standard way for services, devices and partner systems to prove their identity without passwords or bearer tokens.

In normal TLS only the server authenticates. With mTLS, the server sends a **CertificateRequest** message in its encrypted flight, listing acceptable CAs and signature algorithms. The client responds with its own Certificate and CertificateVerify before its Finished. The server validates the client's chain against its own trust store — usually a private CA, not the public web PKI — and the connection fails if the client cannot authenticate.

```mermaid title="Mutual TLS: extra messages in the handshake"
sequenceDiagram
  participant C as Client service
  participant S as Server service
  C->>S: ClientHello
  S->>C: ServerHello, EncryptedExtensions
  S->>C: CertificateRequest, Certificate, CertificateVerify, Finished
  C->>S: Certificate, CertificateVerify, Finished
  Note over S: Validate client chain against private CA; map identity
```

**Why use it?** A bearer token, such as an API key or JSON Web Token (JWT), is valuable to anyone who obtains it: if it leaks into a log, the attacker can use it. An mTLS client proves possession of a private key that never leaves the client, on every connection. Identity is checked before any application code runs, so unauthenticated requests never reach your HTTP stack. And the identity is cryptographic and automatable, which suits fleets of services that start and stop constantly.

**Where it is used:** service-to-service traffic in a **service mesh** such as Istio or Linkerd, where sidecar proxies perform mTLS transparently and rotate short-lived certificates automatically ([[c4-service-mesh]]); **zero-trust** networks, where being inside the network grants nothing and every connection must authenticate; B2B APIs such as banking and payment networks; IoT devices with factory-installed certificates; and Kubernetes itself, where components and kubelets authenticate to the API server with client certificates.

**Authentication is not authorisation.** mTLS tells the server *who* the client is; the server must still decide *what* that client may do. Identities are typically encoded in the certificate's SAN — in the SPIFFE standard used by many meshes, as a URI such as `spiffe://prod.example/ns/payments/sa/payments-api` — and policies say which identities may call which services. A common mistake is to accept any certificate signed by the company CA as authorised for everything.

The operational costs are real. Every client needs a certificate and private key, delivered securely and rotated before expiry; the trust bundle must be distributed to every server; and errors appear as handshake failures with terse messages ("bad certificate", "unknown CA") rather than readable HTTP responses. Through a TLS-terminating load balancer, the client certificate ends at the load balancer, which must then pass identity to the backend — typically in a header such as `X-Forwarded-Client-Cert` that the backend must trust only from the proxy. In Java, a server enables mTLS with `SSLParameters.setNeedClientAuth(true)` and a trust store containing the client CA; Spring Boot exposes this as `server.ssl.client-auth=need`.

## TLS termination & re-encryption {#c4-tls-termination}

**TLS termination** is the point in a system where the TLS connection from the client ends and traffic is decrypted. In most production architectures it is not the application server but a load balancer, reverse proxy, CDN edge or ingress controller in front of it. **Re-encryption** (sometimes "TLS bridging") means that proxy opens a *new* TLS connection to the backend, so traffic is encrypted on both legs.

There are three common patterns:

| Pattern | Client ↔ proxy | Proxy ↔ backend | Proxy sees HTTP? | Typical use |
|---|---|---|---|---|
| Edge termination (offload) | TLS | Plain HTTP | Yes | Simple setups inside a trusted private network |
| Termination + re-encryption | TLS | New TLS | Yes | Default for regulated or zero-trust environments |
| Passthrough | TLS (end-to-end) | Same TLS connection | No | Backend must hold the key, or must see client certs directly |

```mermaid title="Termination and re-encryption at a load balancer"
flowchart LR
  C["Client"] -->|"TLS: public cert for api.example.com"| LB["Load balancer (decrypts, routes on path and headers)"]
  LB -->|"New TLS: internal cert, private CA"| A["App instance 1"]
  LB -->|"New TLS"| B["App instance 2"]
```

**Why terminate at a proxy at all?** A Layer 7 load balancer can only route by path, host header or cookie, add headers, compress, cache, and apply a web application firewall if it can read HTTP ([[c4-l4-vs-l7-lb]]). Terminating at the edge also centralises certificate management: one place holds the public certificates and renews them, instead of every application instance. It offloads handshake CPU from application servers, and it moves the handshake close to users when the edge is a CDN ([[c4-cdn]]), cutting the round trips that dominate latency.

**Why re-encrypt?** With plain HTTP behind the proxy, anyone with access to the internal network — a compromised host, a misconfigured mirror port, a cloud provider's internal path in another region — can read and modify traffic, including credentials and personal data. Regulations such as PCI DSS expect encryption on internal hops that carry cardholder data, and zero-trust designs refuse to treat any network as trusted. The backend certificate usually comes from a private CA, and the proxy must actually *validate* it; a proxy configured to re-encrypt but accept any backend certificate gets encryption without authentication.

**Passthrough** forwards the encrypted bytes untouched, routing by IP and port, or by the plain-text SNI ([[c4-sni-alpn]]). The backend performs the handshake, which is necessary when the backend must see the client's certificate for mTLS or when policy forbids the proxy from holding private keys. The cost is that the proxy cannot do anything that requires reading HTTP.

**Consequences for the application.** Behind a terminating proxy, the application sees connections from the proxy over plain HTTP (or internal TLS), not the client's. It loses three facts it may need: the original scheme, the client's IP address, and the original host. Proxies pass them in headers — the standard `Forwarded` header or the de facto `X-Forwarded-Proto`, `X-Forwarded-For` and `X-Forwarded-Host` ([[c4-proxy-forwarded-headers]]). If the application ignores them, it generates `http://` redirect URLs, sets cookies without `Secure`, or logs the proxy's IP for every client. If it trusts them from *anyone*, a client can forge them. Configure the framework to honour these headers only from known proxy addresses — in Spring Boot, `server.forward-headers-strategy` together with the trusted proxy settings.

## Certificate rotation, revocation & OCSP stapling {#c4-cert-operations}

Certificate operations are the ongoing work of keeping certificates valid: **rotation** replaces certificates (and ideally keys) before they expire, **revocation** declares a certificate invalid before its expiry date, typically because its key was compromised, and **OCSP stapling** is a way for servers to deliver proof of a certificate's revocation status in the handshake. Expired certificates are one of the most common causes of complete, self-inflicted outages, which is why this is treated as an engineering problem, not an administrative one.

**Rotation.** Every certificate expires, and with lifetimes falling toward 47 days, manual renewal through a ticket and a calendar reminder is not sustainable. The reliable pattern is full automation:

1. An ACME client (Certbot, cert-manager in Kubernetes, the load balancer's own integration such as AWS Certificate Manager) renews well before expiry — commonly when about a third of the lifetime remains — so there is time to retry if renewal fails.
2. The new certificate and key are deployed, and the server reloads them **without dropping connections**. Many servers can hot-reload (NGINX on reload, Envoy via its secret discovery service); a Java application may need an SSL bundle that supports reloading, or a rolling restart.
3. The certificate actually served is monitored from outside: alert when the served certificate expires within, say, 14 days, regardless of what the renewal job reports. This catches the classic failure where renewal succeeded but the server kept serving the old file.
4. Rotate intermediates and trust stores too. When a CA changes its intermediate or a root expires, clients with old trust stores fail; the 2021 expiry of a widely used root certificate broke many old devices and outdated Java trust stores.

For internal mTLS, service meshes issue certificates valid for hours to a day and rotate them continuously, making both expiry and compromise much less dangerous.

**Revocation.** If a private key leaks, the certificate remains cryptographically valid until it expires. The CA can revoke it, and clients learn about revocation in one of several ways:

- **Certificate Revocation Lists (CRLs)** — signed lists of revoked serial numbers, published by the CA and downloaded periodically. Historically large and slow, but making a comeback: browsers aggregate CRLs into compact pushed lists (Chrome's CRLSets, Firefox's CRLite).
- **Online Certificate Status Protocol (OCSP)** — the client asks the CA's OCSP responder about one certificate and gets a signed "good" or "revoked" answer. It adds latency to the handshake, leaks which sites the user visits to the CA, and, when the responder is unreachable, most clients **soft-fail** and accept the certificate anyway — so an attacker who can block OCSP traffic defeats it.
- **OCSP stapling** — the *server* periodically fetches a signed, time-limited OCSP response for its own certificate and includes ("staples") it in the handshake. The client gets fresh revocation information with no extra connection and no privacy leak, and the CA's signature means the server cannot forge it. Stapling must be monitored: a server that keeps stapling an expired response causes failures in strict clients.

The ecosystem is moving away from OCSP. The CA/Browser Forum made OCSP optional for public CAs, and Let's Encrypt stopped providing OCSP in 2025 in favour of CRLs. Combined with short certificate lifetimes, the practical direction is that a short-lived certificate expires before revocation would have mattered. For your own systems, the actions are: know how to revoke quickly through your CA's interface or ACME's revoke call, and when a key is compromised, revoke *and* replace it with a new key rather than reissuing a certificate for the old one.

## How a TLS connection works internally

After the handshake, TLS sends data as **records**. Each record carries a 5-byte header (content type, legacy version, length) and up to 16 KB of encrypted payload sealed with AEAD. In TLS 1.3 the real content type is hidden inside the encryption, so observers cannot even distinguish handshake messages from application data after ServerHello. Each direction has its own key and its own sequence number, which feeds the nonce; a reordered, dropped or replayed record fails authentication. Long-lived connections can update their keys in place with a **KeyUpdate** message. Closing sends a `close_notify` alert so that a truncation attack cannot pass off a cut-off response as complete.

Because the record layer runs over TCP, a lost TCP segment stalls all records behind it — one source of head-of-line blocking that QUIC removes by applying TLS 1.3 keys to its own packets. Record size also affects latency: a server that sends a full 16 KB record before the client can decrypt any of it delays the first byte of a page on a slow link, so tuned servers start new connections with small records.

## Inspecting TLS in practice

`openssl s_client` performs a handshake and prints what it sees; [[c4-curl-openssl]] covers these tools in depth. A typical session looks like this (abridged; real output is longer and depends on the server):

```bash
openssl s_client -connect example.com:443 -servername example.com -alpn h2 </dev/null
```

```text
Certificate chain
 0 s:CN=example.com
   i:C=US, O=Example CA, CN=Example Intermediate CA
 1 s:C=US, O=Example CA, CN=Example Intermediate CA
   i:C=US, O=Example CA, CN=Example Root CA
---
New, TLSv1.3, Cipher is TLS_AES_256_GCM_SHA384
ALPN protocol: h2
Verify return code: 0 (ok)
```

Read it as the lesson's concepts: the chain shows the leaf (`0`) and the intermediate (`1`) the server sent, each with subject (`s:`) and issuer (`i:`); the negotiated version and AEAD suite; the ALPN result; and the validation verdict. A missing line `1` reveals an incomplete chain; a non-zero verify code names the failing step. Pass `-servername` explicitly so the right SNI is sent.

## In real systems

- **Edge plus internal PKI.** Public certificates live on CDNs and load balancers, renewed by managed services; internal hops use re-encryption or mesh mTLS with a private CA.
- **Spring Boot** configures server TLS with `server.ssl.*` or SSL bundles, which also let HTTP clients use a custom trust store ([[c6-http2-ssl-bundles]]).
- **Databases and brokers** support TLS with options such as PostgreSQL's `sslmode=verify-full` — and the weaker `require`, which encrypts without verifying the server's identity.
- **Bot detection** fingerprints ClientHello contents (JA3/JA4) because different TLS libraries order extensions and suites differently.
- **Performance tuning** centres on reuse: connection pools, HTTP/2 multiplexing, session resumption, and terminating close to users.

## Trade-offs and alternatives

TLS is the default for any traffic crossing a network you do not fully control, and increasingly for traffic inside networks you do. Its costs are a handshake round trip and some CPU per new connection, plus the operational burden of certificates.

| Option | Gains | Costs |
|---|---|---|
| TLS 1.3 only | Fewer weak options, 1-RTT, forward secrecy guaranteed | Very old clients cannot connect |
| TLS 1.2 + 1.3 | Broad compatibility | Must restrict 1.2 to ECDHE + AEAD suites |
| Session resumption | Less CPU, faster reconnects | Ticket-key management |
| 0-RTT | Saves a round trip on resumption | Replay risk; idempotent requests only |
| mTLS | Strong, automatable client identity | Certificate distribution and rotation for every client |
| Edge termination only | Simple, centralised | Plain text on internal network |
| IPsec / WireGuard VPN | Encrypts all traffic between networks | Authenticates networks or hosts, not individual services or names |

## Common mistakes

- **Disabling certificate validation** ("trust all" `TrustManager`, `curl -k`, `verify=False`) to fix an error, then shipping it. You keep encryption but lose authentication, so any attacker in the middle can impersonate the server. Fix the chain or trust store instead.
- **Serving only the leaf certificate.** Browsers may cope; Java and mobile clients fail. Always serve the full chain.
- **Raw `SSLSocket` without host-name verification.** Set the endpoint identification algorithm to `HTTPS`.
- **Letting certificates expire.** Automate renewal and monitor the certificate actually served.
- **Assuming HTTPS means the client is authenticated or the site is trustworthy.** TLS authenticates the server's name; application authentication and authorisation are separate.
- **Accepting 0-RTT for state-changing requests.** Early data can be replayed.
- **Terminating TLS and forgetting forwarded headers,** which produces `http://` redirects, insecure cookies and wrong client IPs.
- **Enabling HSTS preload before every subdomain supports HTTPS,** which breaks the subdomains that do not.

## Interview perspective

**"How does TLS work?"** Structure the answer around the guarantees: key exchange (ephemeral ECDHE in the ClientHello and ServerHello `key_share`), authentication (certificate chain plus CertificateVerify signature over the transcript), and symmetric AEAD encryption of records. Mention that TLS 1.3 completes in one round trip and encrypts most of the handshake.

**"What is a certificate chain and how is it validated?"** Leaf, intermediates, root in the trust store; signatures, dates, constraints, SAN match, revocation, Certificate Transparency.

**"What is forward secrecy?"** Ephemeral keys mean a later key compromise does not decrypt recorded traffic; TLS 1.3 always provides it for full handshakes.

**Follow-ups** often probe operations: where you would terminate TLS and why, how you would rotate certificates without downtime, what changes with mTLS, and why 0-RTT is restricted. Common traps include claiming TLS encrypts the DNS lookup or always hides the host name, confusing TLS with application security (it does nothing against XSS or SQL injection), and describing SSL 3.0 as current. Strong answers mention AEAD, ALPN for HTTP/2, the full-chain problem, and automated renewal.

## Practice

1. Run `TlsDefaults` on your JDK, then set `p.setProtocols(new String[]{"TLSv1.3"})` and explain who could no longer connect if a server did the same.
2. Modify `AeadDemo` to change the associated data (`header`) instead of the ciphertext before decryption. Predict the result before running it, then explain why.
3. A load balancer terminates TLS and forwards plain HTTP to a Spring Boot app. Users report that login redirects go to `http://`. List the cause and two fixes.
4. Design certificate operations for 200 internal services using mTLS: who issues certificates, how long they live, how they rotate, and how a compromised service is cut off.

```quiz
Q: Why can a TLS 1.3 client send its HTTP request after only one round trip of TLS handshake?
- [ ] TLS 1.3 skips certificate validation on the first connection
- [x] The client sends its ephemeral key share in ClientHello, so keys are agreed when ServerHello arrives
- [ ] The server sends its certificate before the client connects
- [ ] TLS 1.3 reuses the TCP handshake's sequence numbers as keys
> TLS 1.2 needed one round trip to learn the server's parameters before sending key material. TLS 1.3 guesses a group and sends a key share immediately; the certificate is still fully validated in the same flight.
```

```quiz
Q: A server's private key is stolen today. Which traffic can the attacker decrypt from captures made last month over TLS 1.3?
- [ ] All of it, because the certificate key encrypts the session keys
- [ ] Only traffic that used session resumption
- [x] None of the full-handshake traffic, because the session secrets came from discarded ephemeral keys
- [ ] Only traffic that used AES-GCM rather than ChaCha20
> TLS 1.3 uses ephemeral (EC)DHE, and the certificate key only signs. That is forward secrecy. The stolen key lets the attacker impersonate the server from now on, which is why the certificate must be revoked and replaced.
```

```quiz
Q: Why must 0-RTT early data be limited to idempotent requests?
- [ ] Early data is sent unencrypted
- [ ] Early data cannot carry HTTP headers
- [x] An attacker can replay the recorded ClientHello and early data, so the server may process it twice
- [ ] Early data skips certificate validation, so it may reach the wrong server
> Early data is encrypted, but its keys depend only on the resumption PSK and the ClientHello, not on fresh server input, so a recorded copy is accepted again. Repeating a GET is harmless; repeating a payment is not.
```

## Quick revision {#quick-revision}

- TLS gives confidentiality, integrity and authentication over a reliable transport; SSL, TLS 1.0 and 1.1 are obsolete.
- HTTPS = HTTP inside TLS, port 443. Hides path, headers, body; not the IP, sizes, or (without ECH) the host name. HSTS (`max-age`, `includeSubDomains`, `preload`) defeats SSL stripping.
- TLS 1.3 (RFC 8446): ClientHello with `key_share` → ServerHello `key_share` → encrypted EncryptedExtensions, Certificate, CertificateVerify, Finished → client Finished. 1 RTT; HelloRetryRequest adds one.
- Transcript hash in CertificateVerify/Finished blocks downgrades. Suites name only AEAD + hash.
- Certificates: X.509; SAN holds names; wildcard covers one label; leaf → intermediate → root in trust store. Serve the full chain. Validate signatures, dates, constraints, host name, revocation, CT.
- Public certificate lifetimes: 200 days from March 2026, falling to 47 days by 2029. ACME automates DV issuance.
- Raw Java `SSLSocket` does not verify host names unless endpoint identification is set to `HTTPS`.
- SNI: host name in ClientHello for certificate selection and passthrough routing; plain text unless ECH. ALPN: negotiates `h2`/`http/1.1` in the handshake.
- Forward secrecy from ephemeral ECDHE; AEAD (AES-GCM, ChaCha20-Poly1305) encrypts and authenticates each record; nonce reuse is fatal.
- Resumption: NewSessionTicket → PSK; PSK+ECDHE keeps forward secrecy. 0-RTT early data is replayable: idempotent only, `Early-Data: 1`, 425 Too Early.
- mTLS: CertificateRequest; client proves key possession; identity (e.g. SPIFFE URI in SAN) still needs authorisation policy.
- Termination: edge offload, re-encryption, passthrough; honour forwarded headers only from trusted proxies.
- Operations: automate renewal, monitor served expiry, hot-reload; revocation via CRL, OCSP (soft-fail), OCSP stapling; ecosystem moving to CRLs plus short lifetimes.

## Key takeaways {#key-takeaways}

- TLS combines ephemeral key exchange, certificate-based authentication and AEAD encryption to make an untrusted path safe for application data.
- TLS 1.3 completes in one round trip, encrypts most of the handshake, and always provides forward secrecy for full handshakes.
- A certificate proves control of a name, validated through a chain to a trusted root; most real failures are expiry, name mismatch and missing intermediates.
- SNI and ALPN let one address host many sites and many protocols, and determine what a passthrough proxy can see.
- Resumption is a safe performance win; 0-RTT is a trade of latency for replay risk.
- Where TLS terminates, whether internal hops are re-encrypted, and whether clients authenticate with mTLS are architecture decisions with security consequences.
- Certificates must be operated: automated rotation, external expiry monitoring and a practised revocation path prevent the most common TLS outages.
