---
summary: Browsers assume that some web page will eventually find a bug that lets it run arbitrary code inside the renderer, so they lock that process in an operating-system sandbox with almost no privileges. You will learn the threat model behind the sandbox, how the privileged browser process brokers every sensitive request, how each operating system enforces the restrictions, and how the sandbox relates to the same-origin policy, site isolation and the iframe sandbox attribute.
difficulty: advanced
minutes: 45
objectives:
  - Explain the threat model that makes a process sandbox necessary even with a memory-safe language like JavaScript
  - Describe the broker model and trace how a sandboxed renderer obtains a file, a cookie or network data
  - Compare the operating-system mechanisms Chromium, Firefox and Safari use to restrict renderer processes
  - Distinguish the process sandbox from the same-origin policy, site isolation, CSP and the iframe sandbox attribute
  - Explain what a full browser exploit chain needs and why sandbox escapes are rare and valuable
---

## Introduction

A browser runs code written by strangers. Every page you visit sends JavaScript, images, fonts, video and HTML that the browser parses with millions of lines of C++. Bugs in that code are inevitable: Chromium alone fixes hundreds of security bugs a year, and a meaningful fraction are memory-safety bugs — use-after-free, out-of-bounds writes, type confusion in the JIT — that can let a crafted page take control of the process that parsed it.

The **browser security sandbox** is the design that makes such a bug survivable. The code that handles untrusted web content runs in **renderer processes** stripped of nearly every privilege the operating system would normally give a program: they cannot open files, start programs, read other processes' memory, or (in Chromium) even open network sockets. When a renderer needs something, it asks a privileged **browser process** over inter-process communication (IPC), and that process decides whether to allow it.

The result is that compromising a renderer is no longer enough to compromise the computer. An attacker needs a second, independent bug to escape the sandbox. That is why real-world browser attacks are sold and reported as **exploit chains**, and why a frontend engineer should understand what this boundary protects and what it leaves to other mechanisms.

## Before you start

- **Browser processes** — the browser, renderer, GPU and network processes. See [[b3-browser-processes]], [[b3-browser-process]] and [[b3-renderer-process]].
- **Same-origin policy** — the web-level rule about which origins may read each other's data. See [[b3-same-origin]].
- **Site isolation** — one site per renderer process. See [[b3-site-isolation]].
- **The engine in the browser** — what runs inside a renderer. See [[b3-javascript-engine-browser]].

## The intuition

Picture a bank where the tellers handle cash from the public. The bank does not assume tellers will never be tricked; it puts them behind glass, gives them no keys to the vault, and lets them pass requests through a slot to a back office that checks each one. A teller who is fully fooled by a customer can still only do what the slot allows.

The renderer is the teller, the browser process is the back office, and the IPC channel is the slot. The analogy is accurate on the point that matters most: the back office must **check requests against what that teller is entitled to**, not trust the teller's description of who the customer is. Where it breaks down is scale: a browser has many tellers (one or more per site) and the "glass" is enforced by the operating system kernel, not by the browser's own good behaviour.

## The threat model: assume the renderer is compromised

JavaScript is memory-safe: a script cannot write to arbitrary addresses. The engine that runs it, the HTML parser, the image decoders and the font rasteriser are written in C++ and are not. A sequence of carefully crafted inputs can trigger a bug that gives the attacker the ability to run native code inside the renderer process — a **renderer compromise** (also called remote code execution, RCE, in the renderer).

The Chromium security team states the design goal plainly: assume this will happen, and limit what a compromised renderer can do. Concretely, the sandbox aims to make sure that a compromised renderer cannot:

- read or write the user's files, or start other programs;
- install persistent malware or change system settings;
- talk to other processes or devices directly (camera, microphone, USB) without going through the browser;
- read memory of the browser process or of other sites' renderers.

Some damage remains possible. A compromised renderer can do anything the page itself could do and anything its process is allowed to ask for. Without [[b3-site-isolation]], that could include reading other sites' data that happens to share its process; with it, the damage is limited to the sites hosted in that process. This is why sandboxing and site isolation are complementary: the sandbox protects the **machine**, site isolation protects **other sites**.

## The broker model

Chromium calls its design a **broker/target** model. The **broker** is the browser process, which runs with the user's normal privileges and owns the user interface, the profile on disk, the cookie store and the permission prompts. The **targets** are sandboxed child processes: renderers, and with lighter restrictions the GPU, network and utility processes ([[b3-gpu-process]], [[b3-network-process]], [[b3-utility-process]]).

Targets communicate with the broker over **Mojo**, Chromium's IPC system. Every privileged action becomes a message:

```mermaid title="A sandboxed renderer asks for cookies"
sequenceDiagram
  participant R as Renderer for shop.example
  participant B as Browser process
  participant S as Cookie store
  R->>B: Get cookies for https://shop.example
  B->>B: Is this renderer locked to shop.example?
  B->>S: Read cookies for shop.example
  S-->>B: Cookie data
  B-->>R: Cookies (only for its own site)
```

The check in the middle is the heart of the model. The browser process remembers which site each renderer was assigned (its **site lock**) and validates every request against it. If a renderer asks for another site's cookies, its own claim cannot be trusted, so the browser treats the message as evidence of compromise and terminates the renderer (Chromium calls this a "bad message" kill). A toy version of the logic:

```js title="broker.js"
// A toy "browser process" that validates every request from a renderer.
const grantedOrigins = new Map([[7, 'https://shop.example']]); // rendererId -> site

function handleCookieRequest(rendererId, requestedOrigin) {
  const allowed = grantedOrigins.get(rendererId);
  if (allowed !== requestedOrigin) {
    return `reject + kill renderer ${rendererId}: asked for ${requestedOrigin}`;
  }
  return `cookies for ${requestedOrigin}`;
}

console.log(handleCookieRequest(7, 'https://shop.example'));
console.log(handleCookieRequest(7, 'https://bank.example'));
```

```output
cookies for https://shop.example
reject + kill renderer 7: asked for https://bank.example
```

Real Chromium code is far more detailed, but the principle is the same: **identity comes from the broker's records, never from the message**. Many historical sandbox escapes were not kernel exploits at all but IPC handlers in the browser process that forgot this check or mishandled malformed messages.

The same pattern covers the rest of a renderer's needs. A file upload goes through the browser's file picker, and the renderer receives access to only the chosen file. Network requests are made by the network service, which applies the same-origin and CORS rules and Cross-Origin Read Blocking (CORB, now superseded by ORB, Opaque Response Blocking) before data reaches the renderer. Camera and microphone access is granted by the browser after a permission prompt, and the media streams are delivered to the renderer.

## How the operating system enforces it

A sandbox that relied on the browser's own code to refuse things would fail the moment that code was compromised. The restrictions are therefore applied by the **operating system kernel**, which a compromised renderer cannot reconfigure. Each platform has its own tools:

| Platform | Mechanisms used for Chromium renderers (summary) |
|---|---|
| Windows | Restricted access token, low or untrusted integrity level, job object limits, a separate desktop, and mitigation policies such as blocking Win32k system calls; some processes use AppContainer |
| Linux and ChromeOS | User, PID and network namespaces (or a setuid helper on older systems) to hide the rest of the system, plus **seccomp-bpf** filters that reject most system calls |
| macOS | The Seatbelt sandbox with a per-process-type profile that denies file, network and process access |
| Android | Renderers run as isolated services with a separate Linux user id and seccomp filters |

Firefox applies comparable per-platform restrictions to its content processes and, with **Fission** (its site-isolation project, enabled by default since Firefox 95), also separates sites into processes. Safari runs web content in a sandboxed **WebContent** process on macOS and iOS, with separate networking and GPU processes. The details and strength differ between browsers and versions, so treat the table as a summary of Chromium's documented design rather than a guarantee for every browser.

The sandbox is applied at start-up, before any web content is loaded: the process launches, initialises what it needs (fonts, libraries), then **locks itself down** irreversibly. Anything it forgot to open beforehand must be requested from the broker.

### Layers inside the renderer

Browsers increasingly add defences inside the sandboxed process too, so that a single bug is harder to turn into full control. Since 2024 Chromium has enabled the **V8 sandbox** on 64-bit platforms, which confines the JavaScript heap to a reserved region of memory and replaces raw pointers with offsets, so that a corrupted heap object cannot easily read or write the rest of the process. Control-flow integrity, memory allocators that resist use-after-free (such as Chromium's MiraclePtr), and rewriting risky components in memory-safe languages (Rust for some font and image parsers) serve the same goal.

## The sandbox among other "sandboxes"

The word sandbox appears in several unrelated places on the web platform, and mixing them up causes real misunderstandings.

| Mechanism | What it restricts | Enforced by | Who configures it |
|---|---|---|---|
| **Process sandbox** (this lesson) | What a renderer process can do on the operating system | Kernel plus browser process | The browser vendor; not configurable by pages |
| [[b3-same-origin]] policy | Which origins can read each other's DOM, storage and responses | Browser code (and, with site isolation, process boundaries) | The platform; relaxed by CORS or `postMessage` |
| [[b3-site-isolation]] | Which sites can share a renderer process | Browser process assignment | The browser; strengthened by COOP, COEP and origin-keyed agent clusters |
| [[b3-iframe-sandbox]] attribute | What framed content may do: scripts, forms, popups, top navigation | Browser code | The page author, per iframe |
| [[b3-csp]] | Which scripts, styles and connections a page may use | Browser code | The page author, via a header |

The process sandbox protects the user's device from bugs in the browser. The others protect pages from each other or from injected content, and they are policy decisions made by web authors. An `<iframe sandbox>` does not get a separate operating-system sandbox; a cross-site iframe gets a separate process because of site isolation, not because of the attribute.

The iframe attribute is the one you configure most often. With an empty value it applies every restriction, and each `allow-*` token lifts one:

```html title="embed.html"
<!-- Third-party widget: may run scripts and submit forms, nothing else. -->
<iframe
  src="https://widgets.example/poll"
  sandbox="allow-scripts allow-forms"
></iframe>
```

Without `allow-same-origin`, the framed document is treated as having a unique **opaque origin**, so it cannot read cookies or storage for `widgets.example`, and it cannot navigate the top page or open popups. Never combine `allow-scripts` and `allow-same-origin` for content from your **own** origin: the framed script could then reach into the parent through `parent.document` and remove the `sandbox` attribute itself.

## Worked example: following an exploit chain

Security write-ups of real attacks against browsers follow the same structure. Walking through it shows what each layer buys.

1. **Renderer bug.** A crafted page triggers a type confusion bug in the JavaScript engine's optimising compiler. The attacker gains read and write access within the renderer's memory and then executes native code. At this point the attacker controls a process with no file access, no network sockets, and no ability to start programs.
2. **What the attacker can do now.** Anything the page could already do, plus send arbitrary IPC messages to the browser process. With site isolation, other sites' data is in other processes, so it is out of reach.
3. **Sandbox escape.** To go further the attacker needs a second bug: a logic or memory bug in a browser-process IPC handler, in the GPU process, or in the operating system kernel reachable through the few system calls still allowed.
4. **Persistence.** Only after escaping can the attacker install software or read the user's files, often with a third, local privilege-escalation bug.

Each step is a separate vulnerability that must be found, weaponised and kept secret. This is the measurable effect of the sandbox: it multiplies the cost of an attack. Browser vendors' bug bounty programmes pay more for sandbox escapes than for renderer bugs for the same reason.

## In real systems

- **Updates are your users' main defence.** Most exploited browser bugs are fixed within days of discovery. Keeping evergreen browsers updated (and not pinning embedded Chromium versions in Electron apps for months) matters more than any page-level setting.
- **Electron and embedded web views.** Electron runs renderers sandboxed by default since Electron 20, but apps can disable it, enable `nodeIntegration`, or expose powerful IPC handlers through `contextBridge`. Each of those recreates the problem the browser sandbox solves: a cross-site scripting bug in the app becomes code execution on the user's machine. Validate every IPC message in the main process the way Chromium's broker does.
- **Page-level isolation choices.** Sites that handle sensitive data opt into stronger process separation with Cross-Origin-Opener-Policy (COOP) and Cross-Origin-Embedder-Policy (COEP) headers; see [[b3-coop-coep]] and [[b3-cross-origin-isolation]].
- **Diagnostics.** In Chromium, `chrome://sandbox` (on Windows and Linux) shows the sandbox status of each process, and the Task Manager shows how many renderer processes are running.

## Trade-offs and alternatives

Sandboxing costs **memory and complexity**. Every privileged operation becomes an IPC round trip, every process duplicates some memory, and features that need new capabilities (Web Bluetooth, the File System Access API) require new broker interfaces that must be designed and audited carefully. On low-memory Android devices Chromium uses fewer processes and weaker isolation for that reason.

The sandbox also does not stop attacks that stay within web rules. Cross-site scripting, cross-site request forgery, clickjacking and phishing all run as "legitimate" page code, so the sandbox has nothing to block. Those are defended by the same-origin policy, CSP, cookies' `SameSite` attribute, `frame-ancestors`, and careful application code.

The main alternative approaches are complementary rather than competing: memory-safe languages remove whole bug classes at the source, and hardened allocators and JIT restrictions (or disabling the JIT) shrink the renderer's attack surface. Browsers use all of them together.

## Common mistakes

> [!MISTAKE] "JavaScript is sandboxed, so the browser cannot be exploited by a page"
> JavaScript the language is memory-safe, but the engine and parsers that process a page are C++ with real bugs. The process sandbox exists precisely because those bugs are expected.

- **Confusing the iframe `sandbox` attribute with the process sandbox.** The attribute is a web-level permission list chosen by the author; it does not create an operating-system boundary.
- **Trusting what a less-privileged process claims.** In Electron apps or browser extensions, a main process that acts on a renderer's stated origin or file path without checking repeats the classic sandbox-escape bug.
- **Assuming the sandbox protects other sites' data.** It protects the device. Protection between sites in the same process depends on site isolation.
- **Adding `allow-same-origin` and `allow-scripts` to a same-origin iframe.** The framed page can then remove its own sandbox.

> [!WARNING] Disabling the sandbox for convenience
> Flags such as `--no-sandbox` in automated testing, or `sandbox: false` in Electron, are sometimes added to work around environment problems. Never ship them for code that loads untrusted content; they turn every renderer bug into full code execution on the machine.

## Interview perspective

> [!INTERVIEW] "Explain how the browser sandbox works."
> Start with the threat model (renderer compromise is assumed), then the broker model (low-privilege renderers ask the browser process over IPC, which validates against its own records), then the enforcement (kernel mechanisms per operating system), and finish with what it does not cover (web-level attacks, same-process data without site isolation).

Common follow-ups:

- *"If a renderer is compromised, can it read my files?"* — Not directly; it would need a sandbox escape. It can still abuse anything the renderer is allowed to request, which is why the browser checks requests.
- *"How is this different from the same-origin policy?"* — SOP is a web-level rule between origins; the sandbox is an OS-level boundary around processes. Site isolation is the bridge that makes origin boundaries also process boundaries.
- *"What did Spectre change?"* — It showed that code could read memory in its own process without any bug, so the sandbox alone was not enough to protect cross-site data; browsers responded with site isolation and cross-origin isolation for high-resolution timers and `SharedArrayBuffer`.

## Practice

1. Open the browser Task Manager (Shift+Esc in Chrome) on a page that embeds a cross-site iframe. How many processes appear for that tab, and why?
2. For an Electron app that exposes `ipcMain.handle('read-file', (e, path) => fs.readFile(path))`, explain the risk and rewrite the handler's rules so it behaves like a careful broker.
3. Write the `sandbox` attribute for a third-party payment widget that must run scripts, submit a form, and open a popup for 3-D Secure, but must not navigate your page.
4. List the separate bugs an attacker needs to go from "victim visits a page" to "malware runs at login", and which defence each one defeats.

```quiz
Q: A renderer process for `shop.example` sends the browser process a request for `bank.example` cookies. What should a correctly designed browser do?
- [ ] Return the cookies, because the renderer asked with a valid origin string
- [ ] Return an empty cookie list and continue
- [x] Reject the request and treat the renderer as compromised, because it is locked to another site
> The browser trusts its own record of which site the renderer hosts, not the request contents. A request outside that lock can only come from a compromised or buggy renderer, so Chromium terminates it. Returning an empty list silently would hide an attack.
```

```quiz
Q: Which statement about `<iframe sandbox="allow-scripts">` is correct?
- [ ] It runs the iframe in a separate operating-system sandbox process
- [x] It is a web-level restriction: the frame gets an opaque origin and cannot submit forms, open popups or navigate the top page
- [ ] It has no effect on cross-site iframes
> The attribute is enforced by browser code as a permission list chosen by the author. Process separation comes from site isolation, independently of the attribute.
```

```quiz
Q: Why do attackers need an exploit chain rather than a single bug to install malware through a browser?
- [ ] Because JavaScript cannot call native code
- [x] Because the renderer that runs page code is sandboxed by the operating system, so escaping needs a second bug in the browser process, GPU process or kernel
- [ ] Because the same-origin policy blocks file access
> A renderer bug only yields control of a process with almost no privileges. The same-origin policy is a web-level rule and does not govern file system access by native code.
```

## Quick revision {#quick-revision}

- Threat model: some page **will** compromise a renderer; limit the damage.
- Broker/target: privileged browser process (broker) and low-privilege children (targets) talking over IPC (Mojo in Chromium).
- The broker validates each request against its own record (site lock); a mismatched request kills the renderer.
- Enforcement is by the OS kernel: Windows tokens, integrity levels and job objects; Linux namespaces and seccomp-bpf; macOS Seatbelt.
- Inside the renderer: V8 sandbox, hardened allocators, memory-safe components.
- Sandbox protects the **device**; site isolation protects **other sites**; SOP, CSP and the iframe `sandbox` attribute are web-level policies.
- Full compromise needs a chain: renderer bug, then sandbox escape, often then privilege escalation.
- Never ship `--no-sandbox` or Electron `sandbox: false` with untrusted content.

## Key takeaways {#key-takeaways}

- The process sandbox exists because the C++ code parsing web content will have exploitable bugs; its job is to make a compromised renderer nearly powerless.
- All sensitive operations go through the browser process, which must check requests against what it knows about the requester rather than what the requester claims.
- The restrictions are enforced by the operating system, so a compromised renderer cannot switch them off.
- The process sandbox, site isolation, the same-origin policy, CSP and the iframe `sandbox` attribute solve different problems and work together.
- For web developers, the practical lessons are to keep browsers and embedded runtimes updated and to apply the same broker discipline in Electron apps and extensions.
