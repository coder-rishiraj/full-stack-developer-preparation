---
summary: Internationalization prepares a React app so it can be adapted to any language and region without code changes. You will learn how translation catalogs are structured, how the active locale is chosen and stored, how the built-in Intl APIs format numbers, dates, currency and plurals, how libraries like react-i18next and react-intl fit on top, and how to support right-to-left layouts and load translations lazily.
difficulty: intermediate
minutes: 60
objectives:
  - Distinguish internationalization from localization and identify which code changes each requires
  - Design a translation architecture with message keys, ICU messages, fallbacks and missing-key handling
  - Choose and persist a locale using URL, user preference and Accept-Language negotiation
  - Format numbers, currency, dates, relative times and lists with Intl instead of string concatenation
  - Implement pluralization correctly for languages with more than two plural forms
  - Build right-to-left-ready layouts and load translation bundles on demand
---

## Introduction

Imagine a checkout page written for American users. It says `You have 1 items in your cart`, shows the date `3/5/2026`, the price `$1,234.50`, and an arrow icon pointing right to mean "next". Now the company launches in Germany, Poland, Japan and Egypt. Every one of those strings is wrong somewhere. Germans write `1.234,50 €` and read `3/5` as the 3rd of May. Polish has three plural forms for "items", not two. Japanese has no plural form at all. Arabic is read right to left, so the "next" arrow should point left, and the whole layout should mirror.

If the original code built those strings by concatenation — `"You have " + n + " items"` and `"$" + price.toFixed(2)` — then launching each country means editing components. **Internationalization** is the engineering work that avoids that: structuring the app so that language, number formats, dates, plural rules and layout direction come from data chosen at run time, not from code.

For React apps, internationalization touches four layers: where translated text lives and how components look it up; how the app decides which locale to use; how locale-sensitive values are formatted (JavaScript's built-in `Intl` APIs do most of this); and how CSS and layout adapt to right-to-left scripts. This lesson builds each layer in turn, using small runnable examples, then shows how the popular libraries package the same ideas.

## Before you start

- [[b4-context-api]] — the active locale and translation function are usually provided through context.
- [[b1-intl-datetime]] — a first look at `Intl.DateTimeFormat`; this lesson extends it to other formatters.
- [[b1-dynamic-import]] — `import()` returns a promise for a module; lazy translations rely on it.
- [[b4-suspense]] — helpful for loading translation bundles without blank screens.
- [[b5-logical-properties]] — CSS properties such as `margin-inline-start`, needed for right-to-left layouts.

## The intuition

Think of the app's text the way a theatre treats a script performed in several countries. The staging — where actors stand, when lights change — is fixed. The lines are swapped for each country's translation, and some lines change shape because grammar differs ("1 item" versus "5 items" in English, but three forms in Polish). Prices are converted to local conventions. In some countries the whole stage is mirrored.

Internationalization is designing the production so swapping is possible: every line is looked up by a cue name, never spoken from memory. Localization is the actual work of writing each country's script. The analogy stops working in one place: in software, formatting rules for numbers and dates do not need a translator at all — the browser already knows them through `Intl`.

## i18n vs l10n {#b4-i18n-vs-l10n}

**Internationalization (i18n)** is designing and building software so it *can* be adapted to different languages and regions without engineering changes. **Localization (l10n)** is the work of *actually* adapting it for a specific locale: translating text, choosing local images and examples, checking legal requirements, adjusting tone. The numerals are letter counts — "i", 18 letters, "n"; "l", 10 letters, "n". A third abbreviation, **globalization (g11n)**, is sometimes used for the overall business process of both.

A **locale** is the combination of language and regional conventions a user expects. It is written as a **BCP 47 language tag**: `en` (English), `en-GB` (British English), `pt-BR` (Brazilian Portuguese), `zh-Hant-TW` (Chinese in Traditional script, Taiwan), `ar-EG` (Arabic, Egypt). The region matters even when the language is the same: `en-US` writes `3/5/2026` for 5 March, `en-GB` writes `05/03/2026`; `pt-BR` and `pt-PT` differ in vocabulary.

The distinction is practical because it splits the work between people:

| | Internationalization (engineers, once) | Localization (translators and reviewers, per locale) |
|---|---|---|
| Text | Extract every user-visible string into catalogs with keys | Translate the catalogs |
| Numbers, dates, currency | Format through `Intl` with the active locale | Usually nothing; `Intl` already knows the rules |
| Plurals and grammar | Use plural-aware message syntax | Write each plural form |
| Layout | Use logical CSS properties; allow text to grow | Check mirrored layouts and truncation |
| Images and content | Make them swappable per locale | Choose culturally appropriate ones |

A well-internationalized app can add a new language by adding a translation file. A poorly internationalized one needs engineers to touch components for every launch. Some issues are only found during localization — German words are often 30% longer than English ones and overflow fixed-width buttons — which is why engineers test with **pseudo-localization**: an automatic fake locale that transforms strings (`Settings` becomes `[Šéţţîñĝš one two]`) so that hard-coded text, truncation and encoding problems show up before any translator is involved.

## Translation architecture {#b4-translation-architecture}

A **translation architecture** is the design for where user-visible text lives, how components refer to it, and how it reaches the browser. The core idea is that components never contain natural-language strings; they refer to **message keys**, and a **catalog** (also called a resource file or message bundle) per locale maps keys to translated text.

### Keys and catalogs

```json title="locales/en/cart.json"
{
  "cart.title": "Your cart",
  "cart.empty": "Your cart is empty.",
  "cart.items": "{count, plural, one {# item} other {# items}}",
  "cart.greeting": "Welcome back, {name}!"
}
```

Two styles of key are common. **Semantic keys** (`cart.title`) describe the purpose; they are stable when the English wording changes and give translators context through the name. **Source-text keys** use the English text as the key (`t("Your cart")`); they are quick to write but every English edit creates a new key and orphans the translations. Most large apps use semantic keys, organised into **namespaces** (here, `cart`) so a page loads only the catalogs it needs.

Messages contain **placeholders** (`{name}`) for values filled in at run time. Never build a sentence by concatenating translated fragments: `t('welcome') + name + t('back')` assumes word order, and other languages put the name elsewhere. Pass the whole sentence with a placeholder and let the translator place it.

### ICU MessageFormat

The `cart.items` message uses **ICU MessageFormat**, the de facto standard syntax for messages with plurals and choices, supported by react-intl (FormatJS), i18next via a plugin, and most translation platforms. `{count, plural, one {# item} other {# items}}` says: choose a branch by the plural category of `count`, and `#` is replaced by the formatted number. There is also `select` for choices such as grammatical gender (`{gender, select, female {She} male {He} other {They}} replied`). Unicode is standardising a successor, MessageFormat 2, but ICU MessageFormat 1 syntax is what libraries use today.

### Building a minimal `t` function

Libraries do much more, but the core is small. This version looks up a key in the active locale, falls back to a default locale, handles plurals with `Intl.PluralRules`, and fills placeholders. It uses a simple plural-object format rather than full ICU syntax to keep the parser out of the way.

```js title="t.js"
const messages = {
  en: {
    'cart.title': 'Your cart',
    'cart.items': { one: '{count} item', other: '{count} items' },
  },
  pl: {
    'cart.items': {
      one: '{count} produkt', few: '{count} produkty',
      many: '{count} produktów', other: '{count} produktu',
    },
  },
};

function createT(locale, fallback = 'en') {
  const rules = new Intl.PluralRules(locale);
  return function t(key, vars = {}) {
    let entry = messages[locale]?.[key] ?? messages[fallback][key];
    if (entry === undefined) return key; // visible, not a crash
    if (typeof entry === 'object') {
      entry = entry[rules.select(vars.count)] ?? entry.other;
    }
    return entry.replace(/\{(\w+)\}/g, (_, name) => String(vars[name] ?? ''));
  };
}

const tPl = createT('pl');
for (const n of [1, 2, 5, 22]) console.log(tPl('cart.items', { count: n }));
console.log(tPl('cart.title'));
console.log(createT('en')('cart.items', { count: 1 }));
console.log(createT('en')('cart.missing'));
```

```output
1 produkt
2 produkty
5 produktów
22 produkty
Your cart
1 item
cart.missing
```

Walk through the decisions. The Polish catalog has no `cart.title`, so the lookup falls back to English — users see English rather than a blank, which is the right failure for a partially translated locale. A key missing everywhere returns the key itself, which is ugly but visible, so testers notice it; production libraries also log or report missing keys. The plural branch is chosen by `Intl.PluralRules`, which knows that Polish 22 takes the `few` form (more on this in [[b4-pluralization]]). The `pl` locale's PluralRules is used even when the text came from the fallback catalog; real libraries track which locale actually supplied the message.

### Wiring it into React

Components need the current `t` function and must re-render when the locale changes. Context is the natural fit (see [[b4-context-provider]]):

```jsx title="I18nProvider.jsx"
const catalogs = {
  en: { greeting: 'Hello, {name}', switch: 'Switch language' },
  es: { greeting: 'Hola, {name}', switch: 'Cambiar idioma' },
};

const I18nContext = createContext(null);

function I18nProvider({ children }) {
  const [locale, setLocale] = useState('en');
  // Memoise so consumers only re-render when the locale actually changes.
  const value = useMemo(() => {
    const t = (key, vars = {}) =>
      (catalogs[locale][key] ?? key).replace(/\{(\w+)\}/g, (_, k) => vars[k] ?? '');
    return { locale, setLocale, t };
  }, [locale]);
  return <I18nContext.Provider value={value}>{children}</I18nContext.Provider>;
}

function useT() {
  return useContext(I18nContext);
}

function Greeting() {
  const { t, locale, setLocale } = useT();
  return (
    <div lang={locale}>
      <p>{t('greeting', { name: 'Ada' })}</p>
      <button onClick={() => setLocale(locale === 'en' ? 'es' : 'en')}>{t('switch')}</button>
    </div>
  );
}

function App() {
  return (
    <I18nProvider>
      <Greeting />
    </I18nProvider>
  );
}
```

Clicking the button changes `locale`, which creates a new context value, so every component calling `useT()` re-renders with Spanish text. The `lang` attribute matters for accessibility: screen readers choose pronunciation by it, and browsers use it for hyphenation and font selection. In a real app it belongs on `<html>` (see [[b4-locale-management]]).

### Where catalogs come from

In production, engineers add keys with English text in code; an extraction tool (for example `i18next-parser` or `formatjs extract`) collects them into the source catalog; a **Translation Management System** (TMS) such as Crowdin, Lokalise, Phrase or Transifex hands them to translators with context and screenshots; translated catalogs flow back into the repository or a CDN through CI. The architecture's job is to keep that loop automatic, so that translation is never blocked on engineers.

## Locale management {#b4-locale-management}

**Locale management** is deciding which locale the user gets, keeping it consistent across server and client, letting the user change it, and remembering the choice. It is easy to get wrong in ways that frustrate users — forcing a language based on IP address, or forgetting a choice after reload.

### Sources of truth, in priority order

A typical resolution order is:

1. **An explicit locale in the URL**, such as `/fr/products` or `fr.example.com`. URLs are shareable, cacheable and indexable by search engines, which is why public sites prefer them. Search engines expect each language version at its own URL, linked with `hreflang` alternates.
2. **A saved user preference** — a cookie, `localStorage`, or the user's profile in the database for signed-in users.
3. **The browser's language preferences** — the `Accept-Language` header on the server, `navigator.languages` on the client — matched against the locales the app supports.
4. **A default locale.**

Geolocation by IP address is a poor signal for *language*. A Spanish speaker in Germany, travellers, and multilingual countries such as Switzerland and India all get the wrong result. Region can inform things like currency or shipping, but language should follow the user's settings and choices.

### Negotiating against supported locales

The browser sends a ranked list (`fr-CA, fr;q=0.9, en;q=0.8`); the app supports a fixed set. **Locale negotiation** finds the best match, usually falling back from a regional tag to the base language:

```js title="negotiate.js"
function pickLocale(requested, supported, fallback) {
  for (const tag of requested) {
    const exact = supported.find((s) => s.toLowerCase() === tag.toLowerCase());
    if (exact) return exact;
    const lang = new Intl.Locale(tag).language;
    const base = supported.find((s) => new Intl.Locale(s).language === lang);
    if (base) return base;
  }
  return fallback;
}

const supported = ['en', 'fr', 'de', 'pt-BR'];
console.log(pickLocale(['fr-CA', 'en'], supported, 'en'));
console.log(pickLocale(['pt-PT'], supported, 'en'));
console.log(pickLocale(['ja-JP'], supported, 'en'));
console.log(Intl.getCanonicalLocales('EN-us'));
console.log(new Intl.Locale('ar-EG').maximize().toString());
```

```output
fr
pt-BR
en
[ 'en-US' ]
ar-Arab-EG
```

`Intl.Locale` parses a tag into parts (`language`, `script`, `region`), so the function can compare base languages without string slicing. `fr-CA` matches `fr`; `pt-PT` falls back to `pt-BR` because that is the only Portuguese the app has (whether that is acceptable is a product decision — vocabulary differs); Japanese is unsupported, so the default wins. `getCanonicalLocales` normalises casing, and `maximize()` fills in the likely script and region, useful when you need to know the script (for example, to decide text direction). Production apps often use a tested library for negotiation, such as `@formatjs/intl-localematcher`, which implements the more careful "best fit" algorithm.

### Keeping server and client in agreement

In a server-rendered app ([[b4-ssr]]), the server must choose the locale *before* rendering, from the URL, cookie or `Accept-Language`, render HTML in that locale, and pass the choice and its catalog to the client so hydration produces identical output. If the client independently reads `navigator.language` and picks something else, the first client render differs from the server HTML and React reports a hydration mismatch. The same applies to time zones: a date formatted on a server in UTC and again in a browser in Tokyo produces different text, so either pass the time zone explicitly or render time-zone-sensitive values only on the client.

### Applying the locale to the document

When the locale changes, update `<html lang>` and `<html dir>`. In a server-rendered app the server sets them in the HTML; on the client a small effect keeps them in sync:

```jsx title="DocumentLocale.jsx"
const rtlLanguages = new Set(['ar', 'he', 'fa', 'ur']);

function DocumentLocale({ locale }) {
  useEffect(() => {
    const lang = new Intl.Locale(locale).language;
    document.documentElement.lang = locale;
    document.documentElement.dir = rtlLanguages.has(lang) ? 'rtl' : 'ltr';
  }, [locale]);
  return null;
}

function App() {
  const [locale, setLocale] = useState('en');
  return (
    <>
      <DocumentLocale locale={locale} />
      <select value={locale} onChange={(e) => setLocale(e.target.value)} aria-label="Language">
        <option value="en">English</option>
        <option value="ar">العربية</option>
      </select>
      <p>lang and dir follow the selection.</p>
    </>
  );
}
```

A hard-coded list of right-to-left languages is the common approach; `Intl.Locale.prototype.getTextInfo()` (exposed as a `textInfo` getter in some engines) can report direction, but support is still uneven across browsers, so check before relying on it. Language pickers should list each language in its own name ("Deutsch", "العربية", not "German", "Arabic"), because a user who cannot read the current language must still find theirs.

## Intl with React {#b4-intl-react}

**`Intl`** is the JavaScript namespace for locale-aware formatting and comparison, defined by the ECMAScript Internationalization API (ECMA-402) and built into every modern browser and Node.js. It contains constructors such as `Intl.NumberFormat`, `Intl.DateTimeFormat`, `Intl.RelativeTimeFormat`, `Intl.PluralRules`, `Intl.ListFormat`, `Intl.Collator` (locale-aware sorting) and `Intl.DisplayNames` (names of languages, regions and currencies). Each takes a locale and options, and the formatting rules come from the Unicode Common Locale Data Repository (CLDR) shipped with the browser. That means no locale data has to be bundled for formatting.

### The pattern: build a formatter, then format

Each constructor returns a formatter object; you then call `.format(value)` repeatedly.

```js title="intl-basics.js"
const list = new Intl.ListFormat('en', { type: 'conjunction' });
console.log(list.format(['Ana', 'Ben', 'Chen']));

const rtf = new Intl.RelativeTimeFormat('en', { numeric: 'auto' });
console.log(rtf.format(-1, 'day'), '|', rtf.format(3, 'hour'));

const sorted = ['zebra', 'Äpfel', 'apple'].sort(new Intl.Collator('de').compare);
console.log(sorted);

console.log(new Intl.DisplayNames(['en'], { type: 'language' }).of('pt-BR'));
```

```output
Ana, Ben, and Chen
yesterday | in 3 hours
[ 'Äpfel', 'apple', 'zebra' ]
Brazilian Portuguese
```

`ListFormat` produces "and" lists with the locale's comma conventions (English includes the serial comma here; Spanish would give "Ana, Ben y Chen"). `RelativeTimeFormat` with `numeric: 'auto'` says "yesterday" instead of "1 day ago". `Collator` sorts `Äpfel` among the `a` words as German readers expect (it treats `Ä` like `a` at the first level of comparison, so `Äpfel` and `apple` are ordered by their third letters, `f` before `p`), where the default `sort()` compares UTF-16 code units and would put `Äpfel` after `zebra`.

### Formatters are expensive to create

Constructing a formatter resolves locale data and options; calling `.format` on an existing one is much cheaper. In a list of 1,000 rows, creating `new Intl.NumberFormat(...)` inside each row's render repeats that setup 1,000 times per render. Create formatters once per locale and option set, and reuse them — with `useMemo` inside a component, or with a small cache shared by the whole app:

```jsx title="useFormatters.jsx"
const cache = new Map();

function getNumberFormat(locale, options) {
  const key = locale + JSON.stringify(options);
  if (!cache.has(key)) cache.set(key, new Intl.NumberFormat(locale, options));
  return cache.get(key);
}

function Price({ amount, currency, locale }) {
  const fmt = getNumberFormat(locale, { style: 'currency', currency });
  return <span>{fmt.format(amount)}</span>;
}

function App() {
  return (
    <ul>
      {['en-US', 'de-DE', 'ja-JP'].map((loc) => (
        <li key={loc}>
          {loc}: <Price amount={1299.5} currency="EUR" locale={loc} />
        </li>
      ))}
    </ul>
  );
}
```

The module-level cache means every `Price` with the same locale and currency shares one formatter. With the React Compiler ([[b4-react-compiler-performance]]) or `useMemo`, a per-component formatter is also fine; the thing to avoid is building one per value per render.

### Server and client output can differ

Formatted output depends on the CLDR version inside the JavaScript engine. Node and browsers update CLDR on their own schedules, so the exact characters can differ — a famous example is the space before the AM/PM marker in `en-US` times, which changed from a regular space to a narrow no-break space (U+202F) in CLDR 42, breaking tests and causing hydration mismatches in 2022–2023. French number grouping similarly uses a narrow no-break space, not an ordinary space. Two consequences: do not hard-code expected formatted strings in tests that run on different engines without normalising spaces, and in SSR consider formatting dates and times only where both sides are guaranteed to agree, or pass formatted strings from the server.

## react-i18next / react-intl concepts {#b4-i18n-libraries}

Most React apps do not hand-roll translation. The two dominant libraries are **react-i18next** (bindings for the i18next core) and **react-intl** (part of the FormatJS project). They solve the same problems with different philosophies, and understanding the shared concepts makes either easy to pick up.

### Shared concepts

Both provide:

- a **provider** at the root that holds the active locale and loaded messages;
- a **hook** that returns a translate/format function bound to that locale (`useTranslation` returns `t`; `useIntl` returns an `intl` object with `formatMessage`, `formatNumber`, `formatDate`);
- a **component** form for rendering messages with embedded JSX (`<Trans>` in react-i18next, `<FormattedMessage>` in react-intl);
- interpolation, plurals, fallbacks and missing-message reporting.

### react-i18next

i18next is a framework-agnostic core with a plugin ecosystem: backends that load JSON over HTTP, language detectors (URL, cookie, `navigator`), and formatting. Messages use i18next's own syntax by default — `{{name}}` for interpolation and **plural suffixes on keys** (`items_one`, `items_other`, `items_few`) chosen by `Intl.PluralRules` (i18next v21 and later). ICU syntax is available through the `i18next-icu` plugin.

```jsx title="ReactI18nextConcept.jsx"
// Concept sketch: react-i18next is not available in this lesson's runner.
// i18n.init({ resources: { en: { translation: {
//   items_one: '{{count}} item', items_other: '{{count}} items',
//   terms: 'I accept the <1>terms</1>' } } }, lng: 'en' });
import { useTranslation, Trans } from 'react-i18next';

function CartSummary({ count }) {
  const { t, i18n } = useTranslation(); // re-renders when the language changes
  return (
    <>
      <p>{t('items', { count })}</p>
      <Trans i18nKey="terms" components={{ 1: <a href="/terms" /> }} />
      <button onClick={() => i18n.changeLanguage('de')}>Deutsch</button>
    </>
  );
}
```

Passing `count` tells i18next to pick the plural-suffixed key. `<Trans>` solves a real problem: a sentence containing a link must be translated as one unit, but the link is JSX. The translator sees `I accept the <1>terms</1>` and can move the tag; React inserts the real `<a>`. `useTranslation` integrates with Suspense when translations are still loading (the `useSuspense` option, on by default).

### react-intl

react-intl is built around ICU MessageFormat and the `Intl` APIs. Messages are usually **declared in code** with an ID and a default English message, which extraction tooling collects:

```jsx title="ReactIntlConcept.jsx"
// Concept sketch: react-intl is not available in this lesson's runner.
import { IntlProvider, FormattedMessage, useIntl } from 'react-intl';

function CartSummary({ count, total }) {
  const intl = useIntl();
  return (
    <>
      <FormattedMessage
        id="cart.items"
        defaultMessage="{count, plural, one {# item} other {# items}}"
        values={{ count }}
      />
      <p>{intl.formatNumber(total, { style: 'currency', currency: 'EUR' })}</p>
    </>
  );
}

// <IntlProvider locale="de-DE" messages={deMessages} defaultLocale="en">
//   <CartSummary count={3} total={42} />
// </IntlProvider>
```

`defaultMessage` doubles as the English source and as the fallback; the `formatjs extract` command scans for these declarations to build the catalog, and `formatjs compile` can pre-parse messages into an AST so the browser does not parse ICU strings at run time.

### Choosing

| | react-i18next | react-intl |
|---|---|---|
| Message syntax | i18next format (ICU via plugin) | ICU MessageFormat |
| Plurals | Key suffixes (`_one`, `_few`) | Inside the message |
| Source of truth | JSON catalogs, keys in code | Default messages declared in code |
| Ecosystem | Many plugins: backends, detectors, caching | Tight `Intl` integration, compile-time tooling |
| Non-React use | Same core in Node, Vue, vanilla JS | FormatJS core (`@formatjs/intl`) |

Both are mature. Teams already using a TMS often follow its preferred format; teams that want plural logic in the message, readable by translators, lean towards ICU. Next.js App Router projects frequently use **next-intl**, which uses ICU syntax and supports React Server Components, so translations for server-only text never ship to the browser.

## Numbers, dates and currency {#b4-locale-formatting}

**Locale formatting** is presenting numbers, money, dates and times the way the user's locale writes them. The rules differ more than most developers expect: decimal separator (`.` or `,`), grouping (`1,234,567` or `12,34,567` in India), currency symbol position, date order, 12- or 24-hour clocks, and calendars. `Intl.NumberFormat` and `Intl.DateTimeFormat` encode all of this.

### Numbers and currency

```js title="numbers.js"
const n = 1234567.891;
for (const loc of ['en-US', 'de-DE', 'hi-IN', 'fr-FR']) {
  console.log(loc, new Intl.NumberFormat(loc).format(n));
}
const price = new Intl.NumberFormat('ja-JP', { style: 'currency', currency: 'JPY' });
console.log(price.format(4990));
console.log(new Intl.NumberFormat('en-US', { style: 'currency', currency: 'EUR' }).format(19.5));
console.log(new Intl.NumberFormat('de-DE', { style: 'currency', currency: 'EUR' }).format(19.5));
console.log(new Intl.NumberFormat('en', { notation: 'compact' }).format(1530000));
```

```output
en-US 1,234,567.891
de-DE 1.234.567,891
hi-IN 12,34,567.891
fr-FR 1 234 567,891
￥4,990
€19.50
19,50 €
1.5M
```

(Output from Node 22. The French grouping character is a narrow no-break space, shown here as a space.)

Several lessons are packed in. The same number has four spellings. Indian grouping uses lakhs and crores — groups of two after the first three digits. The yen has no minor unit, so `Intl` shows no decimals without being told. The **locale** decides format and the **currency** decides the symbol and decimals, and they are independent: a German user paying in euros sees `19,50 €`, an American paying in euros sees `€19.50`. Never infer the currency from the locale — the currency is a property of the price (what the shop charges), the locale a property of the reader.

Two practical rules about money. Store amounts as integers in minor units (cents) or as decimal strings, not floating-point numbers, because `0.1 + 0.2` is not `0.3` in binary floating point; format at the edge. And show the currency code (`currencyDisplay: 'code'` gives `EUR 19.50`) when symbols are ambiguous — `$` is used by dozens of currencies.

### Dates and times

```js title="dates.js"
const d = new Date(Date.UTC(2026, 2, 5, 14, 30));
for (const loc of ['en-US', 'en-GB', 'de-DE', 'ja-JP']) {
  const fmt = new Intl.DateTimeFormat(loc, {
    dateStyle: 'medium', timeStyle: 'short', timeZone: 'UTC',
  });
  console.log(loc, fmt.format(d));
}
```

```output
en-US Mar 5, 2026, 2:30 PM
en-GB 5 Mar 2026, 14:30
de-DE 05.03.2026, 14:30
ja-JP 2026/03/05 14:30
```

`Date.UTC(2026, 2, ...)` is 5 March, because JavaScript months are zero-based. The example passes `timeZone: 'UTC'` so that the output is the same on any machine; without it, `Intl` uses the runtime's time zone, and the same instant prints as a different hour (or even a different date) in different places. That is the most common date bug in internationalized apps.

The rule: **store and transmit instants in UTC** (ISO 8601 strings such as `2026-03-05T14:30:00Z`, or epoch milliseconds) and **format in the user's time zone** at display time. For a meeting, that is the viewer's zone; for a flight departure, it is usually the airport's zone, passed explicitly as `timeZone: 'Europe/Berlin'`. `dateStyle`/`timeStyle` give locale-appropriate presets; individual options (`year: 'numeric', month: 'long'`) give finer control while the locale still decides order and punctuation. `formatToParts()` returns the pieces as an array when you need to style them separately.

The **Temporal** API, a new built-in date/time library with explicit time-zone and calendar types, is a newer proposal that began shipping in browsers in 2025 (Firefox 139 first); check current support before relying on it without a polyfill.

### In React components

Formatting belongs in render, using the locale from context, with formatters reused as shown in [[b4-intl-react]]. For server-rendered pages, remember that the time zone of the server and the browser can differ — pass an explicit `timeZone` from the user's profile, or format time-sensitive values on the client only after hydration.

## Pluralization {#b4-pluralization}

**Pluralization** is choosing the right form of a message for a count. English has two forms — "1 item", "2 items" — so `count === 1 ? 'item' : 'items'` looks sufficient. It is wrong for most of the world's languages. Unicode CLDR defines up to six **plural categories**: `zero`, `one`, `two`, `few`, `many` and `other`. Each language uses a subset, with its own rules for which numbers fall in each.

```js title="plural-rules.js"
for (const loc of ['en', 'fr', 'ar', 'pl', 'ja']) {
  const pr = new Intl.PluralRules(loc);
  const cats = pr.resolvedOptions().pluralCategories.join(',');
  console.log(loc, cats, [0, 1, 2, 5, 22].map((n) => pr.select(n)).join(' '));
}
console.log(new Intl.PluralRules('en', { type: 'ordinal' }).select(22));
```

```output
en one,other other one other other other
fr many,one,other one one other other other
ar few,many,one,two,zero,other zero one two few many
pl few,many,one,other many one few many few
ja other other other other other other
two
```

Read the rows. English: only 1 is `one`; 0 is `other` ("0 items"). French treats 0 as `one` ("0 article"), so the English rule gives the wrong word for zero; its `many` category is used for very large round numbers such as one million. Arabic uses all six categories. Polish: 2 and 22 are `few`, but 5 and 0 are `many` — the rule depends on the last digits, so a simple `n === 1` check cannot work. Japanese has a single form. The last line shows **ordinal** rules, used for "1st, 2nd, 3rd, 22nd": `22` is in category `two`, which maps to the suffix "nd".

### How messages express plurals

Translators write a branch per category their language needs. In ICU syntax:

```text title="Plural messages in ICU syntax"
en: {count, plural, =0 {Your cart is empty} one {# item} other {# items}}
pl: {count, plural, one {# produkt} few {# produkty} many {# produktów} other {# produktu}}
```

`=0` is an **exact match**, checked before categories; it lets a language say something different for zero ("Your cart is empty") without depending on its plural rules. `other` is required in every plural message and serves as the fallback. In i18next's default format the same information is spread across keys (`items_one`, `items_few`, `items_many`, `items_other`), with `items_zero` not a category in English — i18next supports a special `_zero` key only when configured.

### Pitfalls

- **Concatenating the number and a pluralised noun** separately (`n + ' ' + t('item', {count: n})`) fails in languages where the number goes after the noun or the whole phrase inflects. Pluralise the whole message.
- **Decimals have their own rules.** In English `1.0` and `1.5` are `other` ("1.5 items"); `Intl.PluralRules` takes `minimumFractionDigits` so the category matches what you display.
- **Plural is not the only grammatical variation.** Gender, case and formality also change wording; ICU's `select` covers gender-like choices. Do not try to make one English sentence template fit all languages — give translators whole messages with clear descriptions.

## RTL layouts {#b4-rtl-layouts}

**Right-to-left (RTL) layout** support is making an interface work for scripts read from right to left — Arabic, Hebrew, Persian and Urdu among them, used by hundreds of millions of people. In an RTL locale the whole interface usually mirrors: navigation moves to the right, text aligns right, "back" arrows point right, progress bars fill from the right. The browser handles the text itself; your job is to stop CSS and components from assuming left-to-right.

### Start with `dir`

Setting `dir="rtl"` on `<html>` (as in [[b4-locale-management]]) tells the browser the base direction. Inline text, table column order, flex row order and grid column order all follow it automatically: `flex-direction: row` places the first child on the *right* in RTL. That is why the first rule is to let `dir` do the work rather than writing separate RTL stylesheets.

What does not flip automatically is **physical** CSS: `margin-left`, `padding-right`, `left: 0`, `text-align: left`, `border-top-left-radius`. A rule like `margin-left: 8px` on an icon puts the space on the wrong side in Arabic.

### Logical properties

**CSS logical properties** describe layout relative to the writing direction: `inline-start` is left in LTR and right in RTL; `inline-end` is the opposite; `block-start` and `block-end` correspond to top and bottom in horizontal text. They are supported in all modern browsers (see [[b5-logical-properties]]).

| Physical | Logical |
|---|---|
| `margin-left` | `margin-inline-start` |
| `padding-right` | `padding-inline-end` |
| `left: 0` | `inset-inline-start: 0` |
| `text-align: left` | `text-align: start` |
| `border-top-left-radius` | `border-start-start-radius` |
| `width` / `height` | `inline-size` / `block-size` |

```jsx title="RtlDemo.jsx"
const styles = `
  .chip { display: inline-flex; gap: 6px; border: 1px solid #888;
          padding-block: 4px; padding-inline: 8px 12px; border-radius: 999px; }
  .chip .icon { margin-inline-end: 4px; }
  .back::before { content: "←"; display: inline-block; }
  [dir="rtl"] .back::before { transform: scaleX(-1); }
`;

function Demo({ dir, label, back }) {
  return (
    <div dir={dir} style={{ textAlign: 'start', marginBlockEnd: 12 }}>
      <span className="chip"><span className="icon">★</span>{label}</span>{' '}
      <button className="back">{back}</button>
    </div>
  );
}

function App() {
  return (
    <>
      <style>{styles}</style>
      <Demo dir="ltr" label="Favourite" back="Back" />
      <Demo dir="rtl" label="المفضلة" back="رجوع" />
    </>
  );
}
```

In the RTL block, the chip's star appears on the right of the label with its gap on the left, the extra end padding moves to the left side, and the arrow mirrors — all from one stylesheet. The `dir` attribute can be set on any element, which is useful for embedding a snippet of one direction inside the other. Tailwind CSS has logical utilities (`ms-4`, `pe-2`, `start-0`) and `rtl:`/`ltr:` variants for the remaining cases.

### What to mirror and what not to

Mirror icons that express direction or sequence: back and forward arrows, "next" chevrons, progress indicators, undo/redo (debated; follow platform conventions). Do **not** mirror: media playback controls (play points right in both — it represents tape direction), clocks, logos, checkmarks, images of real objects, charts with a numeric x-axis (often kept left to right; follow your audience's conventions), and phone numbers or code.

### Mixed-direction text

A user name in English inside an Arabic sentence, or a number with a minus sign, can display in a confusing order because of the **Unicode Bidirectional Algorithm**. For user-generated content whose direction you do not know, wrap it in `<bdi>` (bidirectional isolate) or give it `dir="auto"`, which lets the browser pick direction from the first strong character and isolates it from surrounding text.

```jsx title="BdiExample.jsx"
function App() {
  const users = [{ name: 'Sara', score: 12 }, { name: 'إيمان', score: 9 }];
  return (
    <ul>
      {users.map((u) => (
        // Without <bdi>, an Arabic name can pull the following ": 9 points" out of order.
        <li key={u.name}><bdi>{u.name}</bdi>: {u.score} points</li>
      ))}
    </ul>
  );
}
```

The exact visual result depends on the browser's bidi implementation; this was not checked in a browser here. Test RTL with real content and, ideally, a native reader — mirrored layouts often reveal hard-coded `left`/`right` in animations, tooltips and drag handles.

## Lazy-loading translations {#b4-lazy-translations}

**Lazy-loading translations** means downloading only the catalogs the current user needs — their locale, and only the namespaces for the pages they visit — instead of bundling every language into the main JavaScript bundle. An app with 30 languages and 5,000 messages each can easily carry megabytes of text; a user needs one language and, at first, maybe a few hundred messages.

### The idea in code

Dynamic `import()` (see [[b4-dynamic-imports]]) returns a promise for a module, and bundlers such as Vite and webpack put each dynamically imported file in its own chunk. With a template path, the bundler creates one chunk per matching file:

```jsx title="LazyCatalogs.jsx"
// Simulated loader so the example runs without real files.
// In a Vite app this would be: () => import(`./locales/${locale}.json`)
const fakeFiles = {
  en: { hello: 'Hello', loading: 'Loading…' },
  fr: { hello: 'Bonjour', loading: 'Chargement…' },
};
const loadCatalog = (locale) =>
  new Promise((resolve) => setTimeout(() => resolve(fakeFiles[locale]), 500));

const loaded = new Map(); // locale -> catalog, so each is fetched once

function App() {
  const [locale, setLocale] = useState('en');
  const [catalog, setCatalog] = useState(null);

  useEffect(() => {
    let cancelled = false;
    if (loaded.has(locale)) {
      setCatalog(loaded.get(locale));
      return;
    }
    loadCatalog(locale).then((messages) => {
      loaded.set(locale, messages);
      if (!cancelled) setCatalog(messages); // ignore a slower, outdated response
    });
    return () => { cancelled = true; };
  }, [locale]);

  return (
    <>
      <button onClick={() => setLocale(locale === 'en' ? 'fr' : 'en')}>
        Switch to {locale === 'en' ? 'French' : 'English'}
      </button>
      <p>{catalog ? catalog.hello : '…'}</p>
    </>
  );
}
```

On the first switch to French there is a half-second delay while the catalog "downloads"; switching back to English is instant because it is cached in `loaded`, and switching to French again is instant too. The `cancelled` flag protects against a race: if the user switches quickly from English to French and back, the slow French response must not overwrite English. Note that during the French load, the English text stays on screen rather than being blanked — that is usually better than flashing a loading state, and React 19's `useTransition` can make this explicit (see [[b4-suspense]] for the Suspense-based alternative, where the catalog loader suspends and a boundary shows a fallback).

### Splitting by namespace

Large apps split each locale further by feature: `locales/fr/common.json` loaded at startup, `locales/fr/checkout.json` loaded with the checkout route. This pairs naturally with route-based code splitting ([[b4-route-lazy-loading]]): when a route's component chunk loads, its namespace loads alongside it. i18next does this with a backend plugin (`i18next-http-backend`) and `useTranslation('checkout')`; with Suspense enabled, the component suspends until the namespace arrives.

### Avoiding a flash of untranslated content

Two techniques prevent users from seeing keys or the wrong language while catalogs load:

1. **Load the initial catalog before first render.** In a client-only app, await the user's locale catalog before calling `createRoot().render()`, or show a minimal neutral splash. In SSR, the server already knows the locale, renders translated HTML, and embeds the catalog (or just the messages used on the page) for hydration.
2. **Preload likely next namespaces** — for example, start fetching `checkout` when the user adds an item to the cart, or emit `<link rel="preload">` for the locale's catalog in the HTML.

Server Components change the trade-off further: translations used only in server-rendered parts never need to reach the browser at all, which is one reason next-intl and similar libraries support them.

## In real systems

A production React i18n setup typically looks like this. Locales appear in the URL (`/de/...`), negotiated on first visit from `Accept-Language`, remembered in a cookie, and stored in the profile for signed-in users. Messages live in JSON catalogs per locale and namespace, extracted from code automatically and synced with a TMS through CI. A library such as react-i18next, react-intl or next-intl provides context, hooks, ICU plural handling and lazy loading. All numbers, prices and dates go through `Intl`, with currencies taken from data and times stored in UTC. CSS uses logical properties so RTL needs no separate stylesheet. CI runs a pseudo-locale build and fails on missing keys in required locales.

Companies such as Airbnb, Shopify and Atlassian publish engineering posts about exactly these concerns: catalog size, translator context, and keeping text out of components.

## Trade-offs and alternatives

- **Hand-rolled `t` vs a library.** A 30-line function suffices for a few languages and simple plurals. Libraries add ICU parsing, rich-text components, detection, lazy loading and tooling; their cost is bundle size and API surface.
- **Runtime parsing vs precompiled messages.** Parsing ICU strings in the browser costs CPU and requires the parser in the bundle; compiling messages at build time (`formatjs compile`, or i18next with JSON v4 keys and no ICU) removes both.
- **One bundle vs lazy catalogs.** Bundling all locales is simple and avoids loading states but grows with every language. Lazy loading scales but needs caching, race handling and SSR coordination.
- **Machine translation.** Useful for drafts and long-tail content; product UI still needs human review, because short strings lack context ("Save" as in a file, or as in money).

## Common mistakes

- **Concatenating translated fragments.** Word order differs between languages. Translate whole sentences with placeholders.
- **`n === 1 ? singular : plural`.** Wrong for French zero, Polish, Arabic and many others. Use `Intl.PluralRules` or ICU plural messages.
- **Formatting with `toFixed` and string symbols.** `'$' + x.toFixed(2)` is wrong in most locales. Use `Intl.NumberFormat` with `style: 'currency'`.
- **Inferring currency from locale.** Currency belongs to the price, not the reader.
- **Formatting dates without a time zone in SSR.** Server and browser disagree, causing hydration mismatches. Pass `timeZone` explicitly.
- **Creating `Intl` formatters in every render of every row.** Reuse them.
- **Physical CSS (`margin-left`) in a product that supports RTL.** Use logical properties.
- **Choosing language by IP address.** Respect browser settings and explicit user choice.
- **Forgetting `lang` and `dir` on `<html>`.** Screen readers mispronounce, fonts and hyphenation go wrong, and RTL does not apply.

## Interview perspective

**"What is the difference between i18n and l10n?"** i18n is the engineering that makes adaptation possible without code changes; l10n is the per-locale adaptation. Give concrete examples of each.

**"How would you add internationalization to an existing React app?"** Pick a library; add a provider with locale state; extract strings into catalogs with semantic keys (an extraction tool helps); replace manual formatting with `Intl`; decide locale resolution (URL, cookie, `Accept-Language`); set `lang`/`dir`; convert CSS to logical properties; lazy-load catalogs per locale and namespace; add pseudo-localization to CI.

**"Why can't you use `count === 1` for plurals?"** Explain CLDR plural categories with Polish or Arabic, and French zero. A good follow-up is ordinals.

**"What breaks in SSR with i18n?"** Locale chosen differently on server and client, time zones, and CLDR differences between Node and browsers — all leading to hydration mismatches.

## Practice

1. Extend the `createT` function to accept ICU-style `=0` exact matches before plural categories, and verify that `count: 0` in English produces "Your cart is empty".
2. Write a `useFormatters()` hook that reads the locale from context and returns memoised `number`, `currency(code)`, `date` and `relative` formatters.
3. Convert a stylesheet with `margin-left`, `padding-right`, `left` and `text-align: left` to logical properties, then render the component under `dir="rtl"` and list anything that still looks wrong.
4. Implement namespace lazy loading: `common` at startup, `settings` when the settings route mounts, with a cache and race protection.
5. Explain, with output from `Intl.PluralRules`, which categories a translator must supply for Russian (`ru`), and why.

```quiz
Q: A price of 19.5 euros is shown to a user whose locale is en-US. What should the code do?
- [ ] Convert the locale to de-DE because euros are a European currency
- [x] Format with `Intl.NumberFormat('en-US', { style: 'currency', currency: 'EUR' })`, giving `€19.50`
- [ ] Use `'$' + price.toFixed(2)` because the user is American
- [ ] Use `price.toLocaleString()` with no arguments
> The locale decides formatting conventions; the currency is a property of the price. The euro amount must stay in euros, and en-US conventions place the symbol before the number with a period decimal separator. Changing locale or currency to match each other produces the wrong price or the wrong format. `toLocaleString()` with no arguments uses the runtime's default locale and no currency at all.
```

```quiz
Q: In Polish, which plural category does `Intl.PluralRules('pl').select(22)` return?
- [ ] `one`
- [x] `few`
- [ ] `many`
- [ ] `other`
> Polish uses `few` for numbers ending in 2–4, except those ending in 12–14. So 22 is `few` ("22 produkty"), while 5 and 25 are `many`. A rule based on `count === 1` would produce the wrong word for most Polish numbers.
```

```quiz
Q: Why should a component use `margin-inline-start` instead of `margin-left` for space before an icon in an app that supports Arabic?
- [ ] `margin-left` does not work inside flex containers
- [ ] Logical properties are faster to compute
- [x] `margin-inline-start` follows the text direction, so it is on the left in LTR and on the right in RTL
- [ ] Arabic fonts ignore physical margins
> Logical properties are defined relative to the writing direction set by `dir`. A physical `margin-left` stays on the left in RTL, putting the space on the wrong side. Performance and font behaviour are unrelated.
```

```quiz
Q: A server-rendered page shows "Mar 5, 2:30 PM" in the HTML, then React reports a hydration mismatch in a browser in Tokyo. What is the most likely cause?
- [ ] React cannot hydrate text produced by `Intl`
- [x] The date was formatted without an explicit `timeZone`, so server (UTC) and browser (Asia/Tokyo) produced different text
- [ ] The browser does not support `Intl.DateTimeFormat`
- [ ] Hydration mismatches only happen with numbers
> `Intl.DateTimeFormat` uses the runtime's time zone by default. The server and the browser run in different zones, so the same instant formats to a different hour. Pass the user's time zone explicitly or format time-sensitive values only on the client.
```

## Quick revision {#quick-revision}

- i18n = make adaptation possible without code changes (engineers, once). l10n = adapt for a locale (translators, per locale). Locales are BCP 47 tags: `en-GB`, `pt-BR`, `zh-Hant-TW`. Pseudo-localization finds hard-coded text and truncation early.
- Architecture: components use message keys; catalogs per locale and namespace; semantic keys; placeholders, never concatenation; ICU MessageFormat (`plural`, `select`, `#`); fallback locale; visible and reported missing keys; extraction + TMS loop.
- Locale resolution: URL → saved preference → `Accept-Language`/`navigator.languages` → default; negotiate against supported locales (regional → base language); not by IP. Same locale and time zone on server and client. Set `<html lang dir>`. Language names in their own language.
- `Intl`: NumberFormat, DateTimeFormat, RelativeTimeFormat, PluralRules, ListFormat, Collator, DisplayNames; data from CLDR in the engine. Create formatters once and reuse. CLDR differences (narrow no-break spaces) can break tests and hydration.
- Libraries: provider + hook + component. react-i18next: `t`, `{{var}}`, `_one/_few` key suffixes, `<Trans>`, plugins, Suspense. react-intl: ICU, `defaultMessage` in code, `formatjs extract/compile`. next-intl for App Router and Server Components.
- Formatting: locale decides format, currency comes from data; store money in minor units; store instants in UTC and pass `timeZone` when formatting; months are zero-based in `Date`.
- Plurals: CLDR categories zero/one/two/few/many/other; English 2, Polish 4, Arabic 6, Japanese 1; French 0 is `one`; `=0` exact matches; `other` required; ordinals via `type: 'ordinal'`.
- RTL: `dir="rtl"` flips text, flex and grid; physical CSS does not flip — use logical properties; mirror directional icons, not media controls or logos; `<bdi>`/`dir="auto"` for user content.
- Lazy translations: `import()` per locale/namespace; cache; guard races; load initial catalog before first render or via SSR; preload likely namespaces.

## Key takeaways {#key-takeaways}

- Internationalization is an architecture decision: once text, formatting and direction come from locale data, adding a language is a translation task, not an engineering one.
- Components should refer to message keys with whole-sentence messages and placeholders, because grammar and word order differ between languages.
- The built-in `Intl` APIs already know how every locale writes numbers, currency, dates, lists and plural categories; use them instead of string manipulation, and reuse formatter objects.
- Plural rules vary far beyond singular and plural, so plural choice must be delegated to CLDR rules through `Intl.PluralRules` or ICU messages.
- Server and client must agree on locale, time zone and formatting data, or hydration fails.
- Logical CSS properties and the `dir` attribute make right-to-left support mostly automatic, and lazy-loaded catalogs keep the cost of many languages off the initial bundle.
