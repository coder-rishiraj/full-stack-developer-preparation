---
summary: JSONP (JSON with Padding) loaded cross-origin data before CORS existed by running the other server's response as a script. You will learn how it works, why it is a security risk, and how to recognise and replace it in legacy code.
difficulty: intermediate
minutes: 25
objectives:
  - Explain how JSONP uses a script tag to get around the Same-Origin Policy
  - Trace a JSONP request from callback registration to cleanup
  - Identify the security risks of JSONP for both the client and the server
  - Replace a JSONP integration with fetch and CORS
---

## Introduction

Before CORS was widely supported (roughly before 2010–2012, when Internet Explorer 10 shipped full support), a page had no standard way to read data from another origin. But one kind of cross-origin load had always worked: a `<script src="...">` tag can load and execute JavaScript from any server. That is how pages include analytics and CDN libraries. **JSONP**, "JSON with Padding", turned that loophole into a data channel: instead of returning plain JSON, the server returns JavaScript that *calls a function* with the JSON as the argument.

You will not write JSONP for new code — CORS ([[b3-cors]]) replaced it — but you will meet it in old APIs, old jQuery code and security reviews, and understanding why it was abandoned teaches a lot about the Same-Origin Policy.

## Before you start

- **Same-Origin Policy** — scripts cannot read cross-origin responses, but `<script>` can *execute* cross-origin code. See [[b3-same-origin]].
- **CORS** — the modern replacement. See [[b3-cors]].
- **Cross-site scripting** — what happens when untrusted code runs in your page. See [[b3-xss]].

## How JSONP works

The trick has two halves. The page defines a global function and then inserts a script tag whose URL names it:

```js title="jsonp-client.js"
function jsonp(url, callbackName) {
  return new Promise((resolve, reject) => {
    const script = document.createElement('script');
    window[callbackName] = (data) => {
      resolve(data);
      cleanup();
    };
    function cleanup() {
      delete window[callbackName];
      script.remove();
    }
    script.onerror = () => {
      reject(new Error('JSONP request failed'));
      cleanup();
    };
    script.src = `${url}?callback=${encodeURIComponent(callbackName)}`;
    document.head.append(script);
  });
}

// jsonp('https://api.example.com/user/7', 'handleUser').then(console.log);
```

This needs a page and a JSONP server, so the call is shown commented out and not run here. The server, instead of answering `{"id":7,"name":"Ada"}`, wraps the JSON in a call to the named function — the "padding". The program below plays both sides in Node: it builds the response a server would send and then executes it, the way the browser executes a loaded script:

```js title="jsonp-server.js"
// What a JSONP server does: wrap JSON in a call to the function the client named.
function jsonpResponse(callbackName, data) {
  // Without this check, ?callback=alert(document.cookie);foo becomes script injection.
  if (!/^[A-Za-z_$][\w$]*(\.[A-Za-z_$][\w$]*)*$/.test(callbackName)) {
    throw new Error(`rejected callback name: ${callbackName}`);
  }
  return `/**/ typeof ${callbackName} === 'function' && ${callbackName}(${JSON.stringify(data)});`;
}

const body = jsonpResponse('handleUser', { id: 7, name: 'Ada' });
console.log(body);

// What the browser does with that body: run it as script in the page's global scope.
globalThis.handleUser = (user) => console.log('callback got', user.name);
new Function(body)();

try {
  jsonpResponse('alert(1);x', {});
} catch (e) {
  console.log(e.message);
}
```

```output
/**/ typeof handleUser === 'function' && handleUser({"id":7,"name":"Ada"});
callback got Ada
rejected callback name: alert(1);x
```

Read the response line closely, because each part exists for a reason. `handleUser(...)` is the padding that turns data into a function call. The `typeof ... === 'function'` guard avoids a `ReferenceError` if the client already cleaned up (for example after a timeout). The leading `/**/` comment was added by many servers after the 2014 "Rosetta Flash" attack, in which an attacker-chosen callback name made the response begin with bytes a Flash plugin would run as a file; a fixed prefix prevented that. The callback-name check is the server's most important defence: without it, the callback parameter is a direct script-injection point on the API's origin.

jQuery hid all of this behind `$.ajax({ url, dataType: 'jsonp' })` (or `?callback=?` in the URL), generating a random callback name like `jQuery3510..._1700000000`. If you see `dataType: 'jsonp'` in a codebase, that is JSONP.

```mermaid title="A JSONP round trip"
sequenceDiagram
  participant P as Page
  participant S as api.example.com
  P->>P: define window.handleUser
  P->>S: GET /user/7?callback=handleUser via script tag
  S-->>P: handleUser with JSON argument, as JavaScript
  P->>P: browser executes script, callback runs
  P->>P: remove script tag and global
```

## Why it was replaced

**It runs the other server's code with full power in your page.** A JSONP response is not data; it is a script. If the API is compromised, or returns something other than a function call, that code can read your page's DOM, cookies not marked HttpOnly and tokens in storage. Using JSONP means trusting the API as much as your own JavaScript. With CORS, `response.json()` parses data and can never execute anything.

**It leaks data to any website.** The script tag sends the user's cookies for the API's domain (subject to SameSite rules), and *any* page can include it. If `https://api.example.com/me?callback=steal` returns the logged-in user's profile, an attacker's page can define `steal` and read it. This is sometimes called JSON hijacking. There is no `Origin` check in JSONP; the server would have to check `Referer`, which is unreliable. CORS exists precisely so the server can say *which* origins may read.

**It is limited.** Only `GET` (a script tag cannot send a body or custom headers), no status codes or headers visible to the caller, and error handling is only `onerror` — the browser reports load failure but not why, and a server that returns an error page as HTML triggers a syntax error instead. Timeouts must be implemented by hand.

**Modern browser protections fight it.** Servers should send JSONP as `Content-Type: application/javascript` (or `text/javascript`). With `X-Content-Type-Options: nosniff`, browsers refuse to execute a response labelled `application/json` as script, and Cross-Origin Read Blocking (now Opaque Response Blocking in browsers that adopted it) withholds JSON-looking cross-origin responses from `no-cors` loads. A Content Security Policy (CSP) with a strict `script-src` also blocks JSONP endpoints unless their host is allowed — and allowing a host that serves JSONP is a well-known CSP bypass, because an attacker can pick the callback. See [[b3-csp]].

## Replacing JSONP

If the API supports CORS (most that once offered JSONP now do), the replacement is a plain `fetch`:

```js title="replacement.js"
async function getUser(id) {
  const res = await fetch(`https://api.example.com/user/${id}`);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json(); // parsed as data, never executed
}
```

The server adds `Access-Control-Allow-Origin` for your origin (see [[b3-cors-server-config]]) and stops accepting the `callback` parameter, or keeps it only for unauthenticated public data. If the API does not support CORS, call it from your own backend or route it through a same-origin proxy ([[b3-cors-proxy]]) rather than keeping JSONP.

Compared side by side:

| | JSONP | CORS + fetch |
|---|---|---|
| Methods | `GET` only | Any |
| Response handling | Executed as script | Parsed as data |
| Who may read | Any site | Origins the server allows |
| Errors | `onerror` only, no status | Status, headers, body |
| Browser support | Every browser ever | All current browsers |

## Common mistakes

- **Keeping a JSONP endpoint that returns user-specific data.** Any site can read it with the user's cookies. Remove it or restrict it to public data.
- **Not validating the callback name** on the server, which creates reflected XSS on the API origin.
- **Serving JSONP with a JSON content type**, which `nosniff` causes browsers to block.
- **Allowlisting a JSONP-serving host in CSP `script-src`**, giving attackers a script gadget.

## Interview perspective

"What is JSONP and why don't we use it?" A good answer explains the script-tag loophole and the callback padding, then names the problems in order of importance: it executes remote code in your page, it lets any origin read authenticated responses, and it supports only `GET` with no real error handling. Finish with the replacement: CORS with an origin allowlist, or a same-origin proxy.

```quiz
Q: Why could a JSONP endpoint that returns the logged-in user's profile be dangerous?
- [ ] JSONP responses are not cached
- [ ] The callback name is visible in the URL
- [x] Any website can include the script tag, the browser sends the user's cookies, and the attacker's page receives the data in its own callback
- [ ] JSONP only works over HTTP, not HTTPS
> Script tags are exempt from the Same-Origin Policy and have no origin allowlist, so the attacker defines the callback and receives the data. CORS fixes exactly this by letting the server name allowed origins.
```

```quiz
Q: What does the "padding" in JSONP refer to?
- [ ] Extra whitespace that aligns the JSON
- [x] The function call wrapped around the JSON, which turns data into executable script
- [ ] Random bytes added to defeat caching
- [ ] The `/**/` comment at the start of the response
> The JSON is padded with `callbackName(` and `)`. The `/**/` prefix is a later hardening added by some servers, not the padding itself.
```

## Practice

1. Add a timeout to the `jsonp` client that rejects after 5 seconds and still cleans up the global and the script tag.
2. Find three callback names that the server's regular expression rejects and explain what each would have done if accepted.
3. Rewrite a jQuery call `$.ajax({ url, dataType: 'jsonp', success })` using `fetch`, and list what the server must change.

## Quick revision {#quick-revision}

- JSONP: `<script src="...?callback=fn">`; server returns `fn({...})`; browser executes it.
- Works because script tags load cross-origin code; predates CORS.
- Risks: remote code execution in your page; any site can read authenticated data; callback injection on the server.
- Limits: `GET` only, no status/headers, `onerror` only.
- Serve as `application/javascript`; validate callback; `nosniff`, ORB and CSP interfere.
- Replace with `fetch` + CORS, or a backend/proxy.

## Key takeaways {#key-takeaways}

- JSONP turned the script tag's cross-origin exemption into a data channel by wrapping JSON in a function call.
- Because the response executes, JSONP requires trusting the API as much as your own code.
- It has no notion of allowed origins, so authenticated JSONP endpoints leak data to any site.
- CORS gives the same cross-origin reach with data parsing, any method and server-controlled access.
