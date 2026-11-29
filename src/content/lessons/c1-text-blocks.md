---
summary: Text blocks let you write multi-line strings in Java exactly as they should look, without "\n" and + on every line. You will learn the precise rules the compiler uses to strip indentation and trailing spaces, the escape sequences that control line breaks, and where text blocks help or hurt in real code.
difficulty: beginner
minutes: 30
objectives:
  - Write text blocks for JSON, SQL and HTML and predict the exact string they produce
  - Explain how the closing delimiter controls incidental indentation
  - Use the \ and \s escapes to join lines and keep trailing spaces
  - Combine text blocks with formatted() safely, and recognise when not to build SQL this way
---

## Introduction

Before Java 15, embedding a block of JSON, SQL or HTML in Java code looked like this:

```java title="Old.java"
public class Old {
    public static void main(String[] args) {
        String json = "{\n" +
                      "  \"name\": \"Ada\",\n" +
                      "  \"role\": \"admin\"\n" +
                      "}\n";
        System.out.print(json);
    }
}
```

```output
{
  "name": "Ada",
  "role": "admin"
}
```

Every line needs opening and closing quotes, an explicit `\n`, a `+`, and escaped inner quotes. The result is hard to read and hard to edit: paste in a new JSON field and you must rewrite its punctuation by hand.

A **text block** is a string literal that spans several lines and is written between triple quotes, `"""`. It became a standard feature in Java 15 (JEP 378). The compiler turns it into an ordinary `String` — there is no new type and no runtime cost — after applying a few well-defined rules for indentation, line endings and escapes. Those rules are what this lesson is really about, because they decide exactly which characters end up in your string.

## Before you start

- **String basics** — literals, escapes such as `\n` and `\"`, and immutability. See [[c1-strings]].
- **String concatenation and `StringBuilder`** — helpful for comparing approaches. See [[c1-stringbuilder]].

## The intuition

Imagine the text block as a sheet of paper you paste into your code. Your code is indented, so the paper sits a few spaces to the right. The compiler slides the paper back to the left margin before storing it — removing the spaces that were only there because of your code's indentation, and keeping the spaces that are part of the text itself, such as JSON nesting. The question is how far to slide it, and the answer is: as far as the **least-indented line**, where the closing `"""` counts as a line.

## Writing a text block

```java title="TextBlocks.java"
public class TextBlocks {
    public static void main(String[] args) {
        String old = "{\n" +
                     "  \"name\": \"Ada\",\n" +
                     "  \"role\": \"admin\"\n" +
                     "}\n";
        String json = """
            {
              "name": "Ada",
              "role": "admin"
            }
            """;
        System.out.println(old.equals(json));
        System.out.print(json);
        System.out.println(json.lines().count());
    }
}
```

```output
true
{
  "name": "Ada",
  "role": "admin"
}
4
```

The two strings are identical, character for character. Three rules produced that:

1. **The opening `"""` must be followed by a line break.** Content starts on the next line. Writing `"""hello"""` on one line is a compile error ("illegal text block open delimiter sequence, missing line terminator"); for one-line strings, use an ordinary literal.
2. **Inner double quotes need no escaping.** `"name"` is written as-is. Only a run of three quotes needs escaping (`\"""`), since it would otherwise end the block.
3. **The line break before the closing `"""` is part of the string.** Because `"""` sits on its own line, the string ends with `\n`. Put the closing delimiter at the end of the last content line to leave that newline out.

## Incidental indentation and the closing delimiter

The compiler separates **incidental whitespace** (indentation that only exists because the text block sits inside indented code) from **essential whitespace** (indentation that belongs to the content). The algorithm, specified in `String.stripIndent()`, is:

1. Split the content into lines. The line holding the closing delimiter counts, even if it is otherwise empty; fully blank lines do not.
2. Find the smallest number of leading whitespace characters across those lines.
3. Remove that many characters from the start of every non-blank line.
4. Remove trailing whitespace from every line.

So the closing delimiter is your control knob. Compare:

```java title="Indent.java"
public class Indent {
    public static void main(String[] args) {
        String a = """
            <p>hi</p>
        """;
        System.out.print(a.replace(' ', '.'));

        String indented = """
                indented four
            base
            """;
        System.out.print(indented);

        String noTrailing = """
            line one
            line two""";
        System.out.println("[" + noTrailing + "]");
    }
}
```

```output
....<p>hi</p>
    indented four
base
[line one
line two]
```

In `a`, the closing `"""` is four columns to the left of the content, so it is the least-indented line and only its eight spaces are removed; the content keeps four leading spaces (shown as dots). In `indented`, the `base` line and the delimiter set the margin, so the first line keeps its extra four spaces. In `noTrailing`, the closing delimiter is on the last content line, so there is no final newline.

> [!WARNING] Tabs and spaces
> The algorithm counts whitespace characters, not visual columns. A tab counts as one character, the same as a space. If some lines are indented with tabs and others with spaces, the strip can remove the wrong amount. Keep one indentation style in text blocks.

Line endings are normalised too: whatever your source file uses (`\r\n` on Windows, `\n` elsewhere), every line terminator in the text block becomes `\n`. The resulting string is the same on every platform. If you need `\r\n`, for example in an HTTP or CSV protocol, write it explicitly with escapes or call `.replace("\n", "\r\n")`.

## Escape sequences

All ordinary escapes work (`\t`, `\n`, `\"`, `\\`, `A`). Text blocks add two more, both introduced with the feature:

- **`\` at the end of a line** suppresses that line break, joining the line with the next. This keeps long single-line strings readable in source.
- **`\s`** is a single space that is never stripped. Use it to keep trailing spaces that rule 4 would otherwise delete.

```java title="Escapes.java"
public class Escapes {
    public static void main(String[] args) {
        String joined = """
            SELECT id, name \
            FROM users \
            WHERE active = true""";
        System.out.println(joined);

        String spaces = """
            a  \s
            b
            """;
        System.out.println(spaces.replace(' ', '.').replace("\n", "|"));

        String quotes = """
            She said "hi" and \""" is three quotes.
            """;
        System.out.print(quotes);
    }
}
```

```output
SELECT id, name FROM users WHERE active = true
a...|b|
She said "hi" and """ is three quotes.
```

In `joined`, each trailing `\` removes the newline, so the result is one line; the space before each `\` is kept because it is not trailing once the lines are joined. In `spaces`, the two plain spaces after `a` would be trailing whitespace, but `\s` comes after them, so they are no longer at the end of the line and all three survive.

## How it works internally

Text blocks are handled entirely by the compiler. During compilation javac applies three steps in a fixed order: normalise line terminators to `\n`, strip incidental indentation and trailing whitespace, then interpret escape sequences. Escapes are processed last, which is why `\n` or `\s` written inside the block is never stripped — at stripping time it is still two ordinary characters.

The result is stored in the class file's constant pool like any other string literal, so a text block is interned and `==` to an identical ordinary literal in the same program. You can see the processed value with [[c2-javap]] (`javap -v` shows it in the constant pool). At runtime, nothing distinguishes a text block from a string built any other way. The same processing steps are exposed as methods for strings built at runtime: `stripIndent()` and `translateEscapes()` on `String` (Java 15).

## Text blocks with values

Java 21 has no string interpolation. (String templates were previewed in Java 21 and 22 and then withdrawn, so they are not part of the language.) To insert values, use `String.formatted` (Java 15), which works like `String.format` with the string as receiver:

```java title="Formatted.java"
public class Formatted {
    public static void main(String[] args) {
        String tpl = """
            Hello, %s! You have %d new messages.
            """.formatted("Ada", 3);
        System.out.print(tpl);
    }
}
```

```output
Hello, Ada! You have 3 new messages.
```

> [!IMPORTANT] SQL and user input
> A text block makes SQL easy to read, but it does nothing to make it safe. Never use `formatted()` or `+` to put user input into a query — that is SQL injection. Write the query as a text block with `?` placeholders and bind the values with a `PreparedStatement` or your framework's parameter binding.

## In real systems

- **SQL in repositories**: Spring Data `@Query("""...""")` annotations and JDBC templates with multi-line queries. Annotation values accept text blocks because they are compile-time constants.
- **Tests**: expected JSON responses in API tests, input fixtures in parser tests. Comparing against a text block makes the expected shape visible at a glance.
- **Small templates**: email bodies, log banners, generated code snippets. Larger templates belong in resource files or a template engine.
- **Embedded scripts**: GraphQL queries, JavaScript snippets for script engines, YAML in tests.

## Trade-offs and alternatives

Text blocks win whenever a string has several lines or many inner quotes. They cost nothing at runtime. Their limits are that they cannot interpolate, they force a newline after the opening delimiter, and indentation rules can surprise you when you edit the closing delimiter.

For text longer than a screen, or text that non-developers edit (email copy, translations), use a resource file loaded with `getResourceAsStream`, or a template engine such as Thymeleaf. For one short line, a normal literal is clearer than three lines of text block. For strings built in a loop, use `StringBuilder` or `String.join`.

## Common mistakes

**Content on the opening line.** `"""SELECT ..."""` does not compile. Start the content on the next line.

**Unexpected trailing newline.** `assertEquals("ok", """\n    ok\n    """)` fails because the text block ends with `\n`. Put `"""` on the last content line, or call `.strip()`.

**Moving the closing delimiter.** Outdenting it adds leading spaces to every line. Keep it aligned with the content unless you mean to add indentation.

**Relying on trailing spaces.** They are silently stripped. Use `\s` or `\040` for the last one.

**Treating text blocks as a template engine.** `formatted()` with user-controlled values in SQL or HTML causes injection bugs. Bind parameters, or escape for the output context.

## Interview perspective

**"What is a text block, and is it a new type?"** It is a multi-line `String` literal (Java 15), compiled to a normal constant-pool string. No new type, no runtime overhead.

**"How does Java decide how much indentation to remove?"** It removes the minimum common leading whitespace across non-blank lines, counting the closing delimiter's line. A strong answer adds that trailing whitespace is stripped and that escapes are processed after stripping, which is why `\s` works.

**"Does a text block make SQL safe?"** No. It is purely syntax. Safety comes from parameter binding.

## Practice

1. Write a text block containing an HTML `<ul>` with three items, and print it with dots in place of spaces to see exactly what indentation remains.
2. Rewrite a long log message as a text block that produces a single line, using `\` line continuations.
3. Write a text block whose lines must each end in exactly two spaces (Markdown line breaks). Verify with `replace(' ', '.')`.

```quiz
Q: What string does this produce? `String s = """` newline, `____hi` (four spaces then hi) newline, `__"""` (two spaces then closing quotes)
- [ ] `"hi\n"`
- [x] `"  hi\n"`
- [ ] `"    hi\n"`
- [ ] `"    hi"`
> The closing delimiter line has two leading spaces and the content line has four, so the minimum is two. Two spaces are removed from `    hi`, leaving `  hi`, and the line break before the delimiter stays in the string.
```

```quiz
Q: Why does `\s` keep a trailing space when an ordinary space would be removed?
- [ ] `\s` is a non-breaking Unicode space
- [x] Escapes are interpreted after trailing whitespace is stripped, so `\s` is still two visible characters during stripping
- [ ] The compiler never strips the last character of a line
- [ ] `\s` disables indentation stripping for the whole block
> javac normalises line endings, strips incidental and trailing whitespace, and only then translates escapes. `\s` turns into an ordinary space (U+0020) only at that last step.
```

## Quick revision {#quick-revision}

- Text block: `"""` + newline + content + `"""`; standard since Java 15 (JEP 378). Result is an ordinary `String`.
- Opening `"""` must end its line. Closing `"""` on its own line → string ends with `\n`.
- Incidental indentation = min leading whitespace over non-blank lines + the closing delimiter line.
- Trailing whitespace stripped on each line. Line endings normalised to `\n`.
- Order: normalise endings → strip → translate escapes.
- `\` at line end joins lines; `\s` is an unstrippable space; `\"""` escapes three quotes.
- Values: `.formatted(...)`. No interpolation in Java 21 (string templates were withdrawn).
- Not a security feature: bind SQL parameters.

## Key takeaways {#key-takeaways}

- Text blocks make multi-line strings readable without changing what a `String` is.
- The closing delimiter's position decides how much indentation is kept.
- Trailing spaces disappear unless you use `\s`; long lines can be split with a trailing `\`.
- Escapes are processed after stripping, which explains both special escapes.
- Use text blocks for SQL, JSON and test fixtures, but still bind parameters and keep large templates in files.
