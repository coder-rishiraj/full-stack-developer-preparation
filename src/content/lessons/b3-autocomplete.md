---
summary: The `autocomplete` attribute tells the browser and password managers what each field means, so they can fill names, addresses, cards, passwords and one-time codes correctly. You will learn the token grammar, the tokens that matter most, why `autocomplete="off"` often does not do what people expect, and how autofill interacts with your scripts and styles.
difficulty: beginner
minutes: 30
objectives:
  - Explain what autofill does and what information the browser uses to decide what to fill
  - Write correct autocomplete values for login, sign-up, address, payment and one-time-code fields
  - Use section- and shipping/billing prefixes to separate repeated groups of fields
  - Explain how browsers treat autocomplete="off" and choose a better alternative
  - Keep scripts and styles in sync with autofilled values
---

## Introduction

Typing your address on a phone keyboard takes a minute and invites typos. Browsers and password managers remember names, emails, addresses, card details and passwords, and can fill a whole form in one tap — a feature called **autofill**. To fill the right value into the right field, though, the browser must work out what each field *means*. Without help it guesses from the field's `name`, `id`, label text and placeholder, and those guesses are often wrong: is `name="address2"` the second address line or a second address?

The **`autocomplete` attribute** removes the guessing. On `<input>`, `<select>` and `<textarea>`, it states the field's purpose with a standard token such as `email`, `postal-code` or `new-password`. Getting it right is one of the cheapest conversion improvements on any form, it is how password managers know when to save and generate passwords, and it is an accessibility requirement: WCAG 2.1 success criterion 1.3.5 *Identify Input Purpose* (level AA) asks that fields collecting information about the user expose their purpose programmatically, and `autocomplete` is the standard way.

This lesson follows on from [[b3-input-types]] (which type to use) and [[b3-form-events-browser]] (what events autofill triggers). Browser autofill behaviour was described from the HTML standard and vendor documentation, not run.

## Before you start

- **Forms and input types** — `name`, `value` and the common types. See [[b3-forms-browser]] and [[b3-input-types]].
- **Form events** — `input` and `change`. See [[b3-form-events-browser]].

## The intuition

Think of autofill as a helpful assistant who has your details on index cards. Hand them a form with unlabelled boxes and they must guess which box wants which card — sometimes they put your company name in "Full name". Label each box with a standard code from a list they both know — `given-name`, `postal-code`, `cc-number` — and they fill it instantly and correctly. The `autocomplete` attribute is that code. It does not change what the field looks like, what it accepts or what it submits; it only tells the assistant what belongs there.

## How the attribute works

The attribute takes either a simple switch or a sequence of tokens.

**`on` and `off`** are the simple switches. `on` (the default when nothing is said) lets the browser autofill using its own heuristics. `off` asks it not to — with important caveats covered below. Setting `autocomplete` on the `<form>` provides the default for every field in it that does not set its own.

**Detail tokens** name the field's purpose. The full grammar, in order, is:

```text title="autocomplete grammar"
[section-<name>] [shipping | billing] [home | work | mobile | fax | pager] <field-name> [webauthn]
```

Only the field name is required. Everything else refines it:

- `section-<name>` groups fields when the same kind of field appears twice (two passengers, two addresses);
- `shipping` or `billing` marks which address a field belongs to;
- `home`, `work`, `mobile`, `fax`, `pager` qualify contact fields (`tel`, `email`);
- `webauthn` (at the end) marks a username field that can offer passkeys — see below.

### The field names you will use most

| Purpose | Tokens |
|---|---|
| Name | `name`, `given-name`, `family-name`, `additional-name`, `honorific-prefix`, `nickname` |
| Account | `username`, `current-password`, `new-password`, `one-time-code` |
| Contact | `email`, `tel`, `tel-national`, `tel-country-code` |
| Address | `street-address`, `address-line1`, `address-line2`, `address-level2` (city), `address-level1` (state/region), `postal-code`, `country`, `country-name` |
| Payment | `cc-name`, `cc-number`, `cc-exp`, `cc-exp-month`, `cc-exp-year`, `cc-csc`, `cc-type` |
| Other | `organization`, `organization-title`, `bday`, `bday-day`, `bday-month`, `bday-year`, `sex`, `language`, `url`, `photo` |

`address-level2` and `address-level1` are abstract on purpose: the standard does not assume every country has "cities" and "states". Use `street-address` for a single `<textarea>` holding the whole street address and `address-line1`/`address-line2` when it is split into inputs — not both on one form.

## Patterns for real forms

### Login

```html title="login.html"
<form action="/login" method="post">
  <label>Email <input name="email" type="email" autocomplete="username"></label>
  <label>Password
    <input name="password" type="password" autocomplete="current-password">
  </label>
  <button>Sign in</button>
</form>
```

`username` is the token for "the identifier you log in with", even when it is an email address — it tells the password manager which credential this is. `current-password` says "fill the saved password here".

### Sign-up and password change

```html title="signup.html"
<form action="/signup" method="post">
  <input name="email" type="email" autocomplete="username">
  <input name="password" type="password" autocomplete="new-password"
         minlength="12">
  <button>Create account</button>
</form>
```

`new-password` tells the browser not to fill an old password and to offer to **generate** a strong one, then to save it. On a change-password form, use `current-password` for the old field and `new-password` for the new and confirmation fields. Mixing these up is the most common reason password managers misbehave on a site.

### One-time codes

`autocomplete="one-time-code"` lets iOS and Android offer a code received by SMS (and some password managers offer TOTP codes) straight from the keyboard. Combine it with `inputmode="numeric"` as shown in [[b3-input-number-range]].

### Addresses: shipping and billing

```html title="checkout.html"
<fieldset>
  <legend>Shipping address</legend>
  <input name="ship-name" autocomplete="shipping name">
  <input name="ship-line1" autocomplete="shipping address-line1">
  <input name="ship-zip" autocomplete="shipping postal-code">
</fieldset>
<fieldset>
  <legend>Billing address</legend>
  <input name="bill-line1" autocomplete="billing address-line1">
  <input name="bill-zip" autocomplete="billing postal-code">
</fieldset>
```

The prefixes let the browser fill the two blocks from different saved addresses. For genuinely repeated groups that are not shipping/billing — two travellers on a booking — use `section-` names: `section-passenger1 given-name` and `section-passenger2 given-name`.

### Payment cards

Card fields use the `cc-` tokens with **text** inputs (never `type="number"`, for the reasons in [[b3-input-number-range]]): `cc-number` with `inputmode="numeric"`, `cc-exp` for a single "MM/YY" field (or `cc-exp-month` and `cc-exp-year` for two), `cc-csc` for the security code, `cc-name` for the name on card. Browsers will only fill saved card numbers on secure (HTTPS) pages.

### Passkeys: the webauthn token

Appending `webauthn` to a username field — `autocomplete="username webauthn"` — tells the browser that the page supports **conditional mediation**: when the user focuses the field, the autofill menu can list their passkeys alongside saved passwords. The page must also start a `navigator.credentials.get({ mediation: 'conditional', ... })` call. This is supported in current Chrome, Safari and Firefox.

## autocomplete="off" and why it is unreliable

`autocomplete="off"` asks the browser not to save or suggest values for a field. For one-off, sensitive or meaningless values — a CAPTCHA answer, a search box for internal IDs, a single-use transfer reference — it is a reasonable request, and browsers generally honour it for their history of previously typed values.

For **login fields, browsers and password managers deliberately ignore it**. Sites once used `off` to stop password saving "for security", which pushed users toward weak, reused passwords; Chrome, Firefox and Safari now offer to save and fill credentials regardless. Chrome also applies address autofill when it recognises an address form even if `off` is set. So `off` is a hint, not a guarantee, and it cannot be used as a security control.

When you need to stop the browser filling a field with the wrong data — for example a "new user's email" field in an admin panel that keeps getting the admin's own address — give it an accurate token instead. `autocomplete="off"` may be ignored; the precise meaning, or `new-password` for a password field the admin sets for someone else, is understood.

## Autofill, events and styling

Choosing an autofill suggestion is a user action, so the browser fires **`input` and `change`** on each filled field. Frameworks that listen for those events stay in sync. Code that only listens for `keydown`, or validation that only runs on `blur`, will miss autofilled values — another reason to rely on `input` (see [[b3-form-events-browser]]). Some browsers do not expose autofilled values to script until the user interacts with the page, notably for saved passwords on page load, as a privacy measure.

The **`:autofill`** pseudo-class (also available as `:-webkit-autofill`) matches a field the browser has filled. Browsers apply their own background colour to it with high priority; you can style other properties, and many sites use a `box-shadow` inset or a transition to change the visible background. It is supported in all current browsers.

```css title="autofill.css"
input:autofill {
  /* Browsers restrict background-color here; an inset shadow paints over it */
  box-shadow: 0 0 0 100px #eef6ff inset;
}
```

## How it works internally

When a page loads or changes, the browser's autofill system classifies each field. The explicit `autocomplete` token takes precedence; otherwise heuristics read the `name`, `id`, label, placeholder, input type and position, often using regular expressions per language plus crowdsourced server-side predictions (Chrome's) to guess types. Fields are grouped into forms and sections, and a fill operation writes values into a whole section at once, firing events on each field. Credential managers additionally watch for successful submissions — a navigation or a removed form after submitting `current-password` or `new-password` — to decide when to offer saving. That is why correct tokens and a real `<form>` with a submit (rather than loose inputs and a click handler) make saving and filling far more reliable.

## Trade-offs

Correct tokens cost a few characters and help everyone. The risks are on the other side: a wrong token is worse than none, because the browser fills confident nonsense. Do not mark a field with a token unless it truly holds that data, and do not invent tokens — unknown values are treated as if the attribute were absent. Autofill can also fill fields the user does not see (hidden in collapsed sections), which some phishing pages have abused; browsers mitigate this, and you should avoid hiding autofillable fields.

## Common mistakes

- **`autocomplete="off"` on login fields to "stop password saving".** Ignored, and it hurts users.
- **`current-password` on a sign-up form.** Use `new-password` so the browser generates and saves one.
- **Using `email` instead of `username` for the login identifier.** Both may fill, but `username` ties the field to the saved credential.
- **Mixing `street-address` with `address-line1` on one form**, or putting `address-line1` on a textarea that holds the whole address.
- **`type="number"` for card numbers.** Use text with `cc-number` and `inputmode="numeric"`.
- **Missing values after autofill** because logic listened to `keydown` or ran only on `blur`.

## Interview perspective

- *"How do you make password managers work well with your login and sign-up forms?"* — `username`, `current-password`, `new-password`, a real form with a submit, unique `name`/`id` and visible labels.
- *"Does autocomplete=off stop password saving?"* — No; browsers ignore it for credentials, and it should not be a security control.
- *"Which WCAG criterion relates to autocomplete?"* — 1.3.5 Identify Input Purpose.
- *"How would you support passkey autofill?"* — `autocomplete="username webauthn"` plus a conditional-mediation `credentials.get` call.

```quiz
Q: Which autocomplete value fits the password field on a sign-up form?
- [ ] `current-password`
- [x] `new-password`
- [ ] `off`
- [ ] `password`
> `new-password` tells the browser to suggest a generated password and save it; `current-password` would offer an existing saved one. `password` is not a valid token, so it would be ignored.
```

```quiz
Q: An admin form for creating users keeps autofilling the admin's own email into "New user's email". What is the most reliable fix?
- [ ] `autocomplete="off"` on the form
- [ ] Rename the field to something random
- [x] Give the field an accurate token or remove `username` semantics so it is not treated as the login identifier
- [ ] Clear the value in a `load` handler
> Browsers may ignore `off`, random names break the heuristics only by chance, and clearing on load races with autofill. Describing the field accurately is what autofill respects.
```

```quiz
Q: A checkout form has a shipping and a billing postal code. How should they be marked?
- [ ] Both `postal-code`
- [x] `shipping postal-code` and `billing postal-code`
- [ ] `postal-code` and `postal-code-2`
- [ ] `section-1` and `section-2`
> The shipping/billing prefixes tell the browser the fields belong to different addresses. `postal-code-2` is not a token, and a section name alone has no field name.
```

## Practice

1. Add correct tokens to a checkout form with contact, shipping, billing and card sections, and test autofill in your browser.
2. Convert a change-password form so password managers fill the old password and generate the new one.
3. Write a sign-in form that supports passkey autofill with a password fallback.
4. Use `:autofill` to style filled fields consistently in light and dark themes.

## Quick revision {#quick-revision}

- `autocomplete` states a field's purpose for autofill; it does not change validation or submission. Default is `on`; set on `<form>` for a default.
- Grammar: `[section-x] [shipping|billing] [home|work|mobile|fax|pager] field-name [webauthn]`.
- Login: `username` + `current-password`. Sign-up/change: `new-password`. Codes: `one-time-code`.
- Address: `street-address` (textarea) or `address-line1/2`, `address-level2` (city), `address-level1` (region), `postal-code`, `country`.
- Cards: `cc-name`, `cc-number`, `cc-exp` (or `-month`/`-year`), `cc-csc` — text inputs, HTTPS only.
- `off` is a hint: ignored for credentials and sometimes addresses; never a security control. Prefer accurate tokens.
- Autofill fires `input` and `change`; `:autofill` styles filled fields.
- WCAG 2.1 SC 1.3.5 requires identifiable input purpose.

## Key takeaways {#key-takeaways}

- Autofill works best when every field says what it is with a standard token.
- `current-password` and `new-password` are the difference between a password manager that helps and one that gets in the way.
- Prefixes and sections let the browser fill repeated address groups correctly.
- Do not rely on `autocomplete="off"`; describe fields accurately instead.
- Listen for `input`, not keys, so autofilled values reach your code.
