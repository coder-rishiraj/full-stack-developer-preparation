---
summary: The ApplicationContext is more than a bean factory — it is also an event bus, a resource loader and a source of translated messages. You will learn how to publish and listen to events (including after a transaction commits), how to load files from the classpath, filesystem or URLs through one abstraction, and how MessageSource turns message codes into localized text.
difficulty: intermediate
minutes: 55
objectives:
  - Publish application events and explain why Spring listeners run synchronously on the publisher's thread by default
  - Write @EventListener and @TransactionalEventListener methods and choose the right transaction phase
  - Load files with Resource and ResourceLoader using classpath:, file: and classpath*: locations, and avoid getFile() inside a JAR
  - Configure a MessageSource and resolve localized messages with arguments, fallbacks and correct apostrophe escaping
---

## Introduction

When people first learn Spring they meet the **ApplicationContext** as the container that creates beans. But the interface extends several others, and three of them give every Spring application services that have nothing to do with creating objects:

- `ApplicationEventPublisher` — an in-process **event bus**. One bean announces "an order was placed"; any number of other beans react, without the publisher knowing who they are.
- `ResourceLoader` — a uniform way to read files and other resources, whether they sit inside the JAR, on disk or behind a URL.
- `MessageSource` — **internationalization (i18n)**: resolving a message code such as `order.shipped` into "Order A-17 shipped" in English or "Bestellung A-17 versandt" in German.

These are small APIs, but they appear in real code constantly. Events decouple modules and remove circular dependencies; transactional events let you send an email only after the database commit has succeeded. Resource loading is how applications read templates, SQL scripts and certificates. `MessageSource` is behind validation error messages and every translated string in a server-rendered page or API error.

## Before you start

- **The ApplicationContext** — what it is and how it differs from a bare `BeanFactory`. See [[c5-applicationcontext]] and [[c5-beanfactory-vs-context]].
- **Dependency injection** — every example injects the publisher, loader or message source like any other bean. See [[c5-di]].
- **Transactions (for transactional events)** — what commit and rollback mean. See [[c7-transactions]]; how `@Transactional` works through proxies is in [[c5-transactional-as-aop]].
- **SpEL (for listener conditions)** — see [[c5-spel-injection]].

## The intuition

A Spring application context is like the front office of a building. It hires the staff (beans), but it also runs the building's public address system, keeps the archive room, and holds the phrasebook for visitors.

The **public address system** is events. Someone at reception announces "delivery for floor 3"; whoever cares reacts. The announcer does not need to know who is listening. Unlike a real PA system, though, Spring's announcer waits: by default every listener finishes reacting before the announcement call returns, and if a listener trips, the announcer falls over too. That detail drives most of the design decisions in the events sections.

The **archive room** is the resource loader. You ask for "the contract template" by a location string, and the clerk knows whether to fetch it from the building's own shelves (the classpath), a filing cabinet across town (the filesystem) or by courier (a URL).

The **phrasebook** is the message source. Staff always speak in codes ("greeting.welcome"), and the phrasebook gives the right sentence for each visitor's language, falling back to a default language when a phrase has not been translated.

## ApplicationEvent & ApplicationPublisher {#c5-application-events}

An **application event** is an object that describes something that happened inside your application — an order was placed, a user registered, the context finished starting. The **publisher** is the component that hands the event to Spring; Spring then calls every **listener** registered for that event's type. The interface for publishing is `ApplicationEventPublisher` (the topic title's "ApplicationPublisher"), and every `ApplicationContext` implements it.

### Why use events

Consider an `OrderService` that, after placing an order, must send a confirmation email, update loyalty points and record analytics. Calling each directly makes `OrderService` depend on three unrelated services; adding a fourth reaction means editing it again; and if one of those services also needs `OrderService`, you have a cycle ([[c5-circular-dependencies]]). With an event, `OrderService` depends on one thing — the publisher — and each reaction is a separate listener that can be added or removed without touching the order code.

### Publishing

Since Spring 4.2, any object can be an event; it does not need to extend `ApplicationEvent`. A Java record is the natural choice: immutable, with a clear name.

```java title="OrderService.java"
public record OrderPlaced(String orderId, String customerEmail, long totalCents) {}

@Service
class OrderService {
    private final ApplicationEventPublisher events;

    OrderService(ApplicationEventPublisher events) {
        this.events = events;
    }

    void place(String orderId, String email, long total) {
        // ... save the order ...
        events.publishEvent(new OrderPlaced(orderId, email, total));
    }
}
```

A plain object passed to `publishEvent` is wrapped by Spring in a `PayloadApplicationEvent`, but listeners can still declare the record type directly. The older style, extending `ApplicationEvent` and passing a `source` to its constructor, still works and is how Spring's own events are defined; new code rarely needs it.

Inject `ApplicationEventPublisher` rather than the whole `ApplicationContext`: it states exactly what the class uses, and a unit test can pass a simple recording fake.

### Listening with ApplicationListener

The original listener API is an interface:

```java title="AnalyticsListener.java"
@Component
class AnalyticsListener implements ApplicationListener<PayloadApplicationEvent<OrderPlaced>> {
    @Override
    public void onApplicationEvent(PayloadApplicationEvent<OrderPlaced> event) {
        OrderPlaced order = event.getPayload();
        // record analytics
    }
}
```

The generic type selects which events the listener receives. For payload events the interface form is awkward, which is why the annotation form covered in the next section is the usual choice. `ApplicationListener` remains useful for Spring's own lifecycle events and for listeners registered programmatically.

### Synchronous by default

This is the most important fact about Spring events: **by default, `publishEvent` calls each listener directly, one after another, on the publisher's thread, and returns only when all have finished.** The component doing this is the `ApplicationEventMulticaster`; the default `SimpleApplicationEventMulticaster` has no executor configured.

Three consequences follow, and the program below models them with plain Java (not Spring) so you can see each one.

```java title="ToyEvents.java"
import java.util.*;
import java.util.function.*;

public class ToyEvents {
    record OrderPlaced(String id) {}

    // Like SimpleApplicationEventMulticaster with no executor: listeners
    // are called one after another, on the publisher's own thread.
    static final List<Consumer<Object>> listeners = new ArrayList<>();

    static void publish(Object event) {
        for (Consumer<Object> l : listeners) l.accept(event);
    }

    public static void main(String[] args) {
        listeners.add(e -> System.out.println("email   on " + Thread.currentThread().getName()
            + ": " + e));
        listeners.add(e -> { throw new IllegalStateException("analytics down"); });
        listeners.add(e -> System.out.println("loyalty on " + Thread.currentThread().getName()));

        System.out.println("publishing on " + Thread.currentThread().getName());
        try {
            publish(new OrderPlaced("o-1"));
            System.out.println("order committed");
        } catch (IllegalStateException ex) {
            System.out.println("publisher saw: " + ex.getMessage());
        }
    }
}
```

```output
publishing on main
email   on main: OrderPlaced[id=o-1]
publisher saw: analytics down
```

First, the listener runs on `main`, the same thread as the publisher — so it shares the publisher's `ThreadLocal` state, including the current transaction and security context. Second, the failing analytics listener's exception propagated straight out of `publish`, so "order committed" never printed. In Spring, an exception from a synchronous listener propagates out of `publishEvent`; inside a `@Transactional` method that means the whole transaction rolls back because analytics was down. Third, the loyalty listener never ran: once one listener throws, the remaining ones are skipped.

Synchrony is a deliberate default. It keeps behaviour predictable — the order of effects is the order of code — and lets listeners participate in the caller's transaction. When you want isolation instead, you opt in: make a listener `@Async`, configure the multicaster with an executor (which makes *all* listeners asynchronous), or set an `ErrorHandler` on the multicaster to log listener exceptions instead of propagating them.

### Built-in events

The context publishes its own lifecycle events, which are useful hooks:

| Event | Published when |
|---|---|
| `ContextRefreshedEvent` | The context has been refreshed: all singletons created (also on each re-refresh) |
| `ContextStartedEvent` / `ContextStoppedEvent` | `start()` / `stop()` called explicitly on the context |
| `ContextClosedEvent` | The context is closing, before singletons are destroyed |
| `ApplicationReadyEvent` (Boot) | The application has started and is ready to serve requests |
| `ApplicationFailedEvent` (Boot) | Startup failed |

`ApplicationReadyEvent` is the right place for "do this once the app is up", such as warming a cache; `ContextRefreshedEvent` can fire more than once in applications with parent and child contexts.

## @EventListener & Transactional Events {#c5-event-listener}

`@EventListener` turns any public method of a bean into an event listener. The method's parameter type decides which events it receives. `@TransactionalEventListener` is a variant that delays the call until the surrounding database transaction reaches a chosen phase, most often after a successful commit.

### @EventListener basics

```java title="OrderListeners.java"
@Component
class OrderListeners {

    @EventListener
    void sendConfirmation(OrderPlaced e) {
        // send email to e.customerEmail()
    }

    @EventListener(condition = "#e.totalCents() >= 100000")
    @Order(1)
    void flagLargeOrder(OrderPlaced e) {
        // alert the fraud team
    }

    @EventListener
    LoyaltyPointsAwarded award(OrderPlaced e) {
        return new LoyaltyPointsAwarded(e.customerEmail(), e.totalCents() / 100);
    }

    @EventListener(ApplicationReadyEvent.class)
    void onReady() {
        // runs once the application is ready
    }
}
```

Each method shows a feature:

- **Parameter type as filter.** `sendConfirmation` receives every `OrderPlaced`, and also events of subtypes.
- **Conditions.** `condition` is a SpEL expression evaluated per event; the listener is called only when it is true. `#e` refers to the parameter by name (requires `-parameters`, which Boot sets) and `#root.event` to the event itself.
- **Ordering.** `@Order` orders listeners for the same event; lower values run first. Without it, the order is not guaranteed.
- **Return values are published.** A non-null return value is published as a new event, so `award` chains `OrderPlaced` into `LoyaltyPointsAwarded`. Returning a collection or array publishes each element.
- **No parameter.** Listing event classes in the annotation lets the method take no argument, or listen to several types.

`@EventListener` is processed by `EventListenerMethodProcessor`, which, after singletons are created, finds annotated methods and registers an adapter listener for each. If the bean is proxied (for example `@Transactional`), the listener is invoked through the proxy, so the method's own annotations apply.

### Asynchronous listeners

Adding `@Async` makes a listener run on a task executor instead of the publisher's thread. It requires `@EnableAsync` ([[c6-enable-async]]). The publisher then returns immediately and an exception in the listener no longer reaches it — it goes to the `AsyncUncaughtExceptionHandler`. The listener also no longer sees the publisher's transaction or security context, and a return value is not published as an event. Use it for slow, independent work like calling an external API, and make sure failures are logged or retried, because no one else will see them.

### Why transactional events exist

Here is a common bug with synchronous listeners:

```java title="The problem"
@Transactional
public void place(Order order) {
    repository.save(order);
    events.publishEvent(new OrderPlaced(order.id(), order.email(), order.total()));
    inventory.reserve(order);   // throws: out of stock, the transaction rolls back
}
```

The email listener runs during `publishEvent`, before `inventory.reserve` fails. The customer receives "your order is confirmed", and then the order is rolled back and does not exist. The listener reacted to something that, from the database's point of view, never happened. Making the listener `@Async` does not fix it either: it may run before the commit and read data that is not yet visible, or after a rollback.

### @TransactionalEventListener

```java title="ConfirmationEmail.java"
@Component
class ConfirmationEmail {

    @TransactionalEventListener   // phase = AFTER_COMMIT by default
    void send(OrderPlaced e) {
        // runs only if the transaction that published the event committed
    }
}
```

When an event is published inside an active transaction, Spring does not call this listener immediately. It registers a **transaction synchronization** with the current transaction and calls the listener when the transaction reaches the chosen phase:

| Phase | Called | Typical use |
|---|---|---|
| `AFTER_COMMIT` (default) | After a successful commit | Emails, messages to other systems, cache eviction |
| `AFTER_ROLLBACK` | After a rollback | Compensating notifications, metrics |
| `AFTER_COMPLETION` | After commit or rollback | Cleanup that must always happen |
| `BEFORE_COMMIT` | Just before commit, still inside the transaction | Last-moment validation or writes that must be atomic with the transaction |

Three rules catch most people out:

1. **No transaction, no call.** If the event is published outside any transaction, a `@TransactionalEventListener` is silently not invoked. Set `fallbackExecution = true` to run it immediately in that case.
2. **After commit, the transaction is over.** In `AFTER_COMMIT` the original transaction has committed but its resources may still be bound to the thread. Database writes made here through `@Transactional` with default propagation join a transaction that will not commit again, so they are lost. Writes in an after-commit listener need `@Transactional(propagation = REQUIRES_NEW)`. Spring Framework 6.1 rejects at startup a `@TransactionalEventListener` method annotated `@Transactional` unless the propagation is `REQUIRES_NEW` or `NOT_SUPPORTED`, which turns this silent bug into an error.
3. **Exceptions do not undo the commit.** An exception in an `AFTER_COMMIT` listener cannot roll back a transaction that has already committed. If the email fails, the order still exists. For "must eventually happen" side effects, record the intent in the same transaction (an outbox table) and process it reliably — see [[c7-transaction-boundaries]].

```mermaid title="Event published inside a transaction"
sequenceDiagram
  participant S as OrderService
  participant P as Publisher
  participant L1 as "@EventListener"
  participant TX as Transaction
  participant L2 as "@TransactionalEventListener"
  S->>TX: begin
  S->>P: publishEvent(OrderPlaced)
  P->>L1: call now, same thread and transaction
  P->>TX: register synchronization for L2
  S->>TX: commit
  TX->>L2: afterCommit: call listener
```

## Resource & ResourceLoader {#c5-resource-loader}

`Resource` is Spring's interface for "something you can read bytes from", wherever it lives: a file inside the application JAR, a file on disk, a URL, a servlet context path or an in-memory byte array. `ResourceLoader` is the interface that turns a **location string** such as `classpath:templates/invoice.html` into a `Resource`. Every `ApplicationContext` is a `ResourceLoader`.

### Why not java.io.File or URL

`java.io.File` works only for real files on disk. Once your application is packaged as a JAR, files under `src/main/resources` are entries inside a ZIP, not files, and `new File("templates/invoice.html")` finds nothing. `java.net.URL` can point into a JAR, but it has no simple "does this exist?" check, and classpath URLs need a class loader. `Resource` gives one API over all of these:

| Method | Meaning |
|---|---|
| `exists()` | Whether the resource is actually there |
| `getInputStream()` | A new stream each call; the caller must close it |
| `getContentAsString(Charset)` | Read it all as text (Spring 6.0+) |
| `getFilename()` | The last path segment |
| `getURL()` / `getURI()` | Its location |
| `getFile()` | A `java.io.File` — **only** if it really is a file on disk |
| `isReadable()`, `contentLength()`, `lastModified()` | Metadata where available |

### Implementations and prefixes

| Prefix | Example | Implementation | Reads from |
|---|---|---|---|
| `classpath:` | `classpath:db/schema.sql` | `ClassPathResource` | The class loader: your JAR and dependencies |
| `file:` | `file:/etc/shop/keys.pem` | `FileUrlResource` / `FileSystemResource` | The filesystem |
| `https:` | `https://example.com/rates.json` | `UrlResource` | The network |
| none | `templates/invoice.html` | Depends on the context | See below |

A location with **no prefix** is interpreted by the context that loads it: a `ClassPathXmlApplicationContext` and a Spring Boot application treat it as a classpath path, a `FileSystemXmlApplicationContext` as a file path, and a web application context as a path in the web application root. That dependence is a reason to always write the prefix.

`ByteArrayResource` and `InputStreamResource` wrap in-memory data; the latter can be read only once, so prefer the former when you can.

### Using resources

The simplest way is to let Spring convert a location to a `Resource` during injection:

```java title="InvoiceRenderer.java"
@Component
class InvoiceRenderer {
    private final String template;

    InvoiceRenderer(@Value("classpath:templates/invoice.html") Resource templateFile)
            throws IOException {
        this.template = templateFile.getContentAsString(StandardCharsets.UTF_8);
    }
}
```

The location could equally come from configuration, `@Value("${invoice.template:classpath:templates/invoice.html}")`, so production can point at a file outside the JAR without a code change. For locations decided at runtime, inject `ResourceLoader` and call `loader.getResource(location)`.

`getResource` never returns `null` and never throws for a missing resource; it returns a handle, and `exists()` or the first read tells you whether there is anything behind it. Opening a missing classpath resource throws `FileNotFoundException`.

### Patterns and classpath*:

To load many resources at once, use a `ResourcePatternResolver` — again, every `ApplicationContext` is one:

```java title="Loading every migration script"
Resource[] scripts = context.getResources("classpath*:db/migrations/*.sql");
```

Ant-style wildcards (`*`, `**`, `?`) match paths. The `classpath*:` prefix means "search **every** classpath root", which matters when several JARs contain the same folder — each module of an application contributing its own `db/migrations`, say. Plain `classpath:` with a pattern searches only the first matching root, so scripts from other JARs are silently missed.

> [!WARNING] getFile() fails inside a JAR
> Code that calls `resource.getFile()` passes every test run from the IDE, where `src/main/resources` is a real directory, and throws `FileNotFoundException` in production, where the resource is a JAR entry. Read resources through `getInputStream()` or `getContentAsString()`. If a library insists on a file path, copy the stream to a temporary file first.

## MessageSource & i18n {#c5-messagesource}

`MessageSource` is the Spring interface for resolving a **message code** — a stable key like `order.shipped` — into human-readable text for a given **locale** (a language and optional region, such as `en-US` or `de-DE`), filling in arguments along the way. It is Spring's foundation for **internationalization (i18n)**: writing code once and showing text in many languages.

### The JDK machinery underneath

`MessageSource` builds on two JDK classes, and understanding them explains its behaviour. `ResourceBundle` finds the right set of messages for a locale, falling back from `de_DE` to `de` to the base bundle. `MessageFormat` fills placeholders like `{0}` and formats numbers, dates and plurals for the locale. The program below uses only the JDK; Spring's `ResourceBundleMessageSource` performs the same two steps with bundles loaded from `messages*.properties` files.

```java title="I18n.java"
import java.text.MessageFormat;
import java.util.*;

public class I18n {
    public static class Messages extends ListResourceBundle {
        protected Object[][] getContents() {
            return new Object[][] {
                {"cart.items", "You have {0,choice,0#no items|1#one item|1<{0,number,integer} items}"},
                {"order.shipped", "Order {0} shipped on {1,date,long}"},
                {"quote.bad", "Don't forget {0}"},
                {"quote.good", "Don''t forget {0}"}
            };
        }
    }
    public static class Messages_de extends ListResourceBundle {
        protected Object[][] getContents() {
            return new Object[][] {
                {"order.shipped", "Bestellung {0} versandt am {1,date,long}"}
            };
        }
    }

    static String msg(String code, Locale locale, Object... args) {
        ResourceBundle b = ResourceBundle.getBundle("I18n$Messages", locale);
        return new MessageFormat(b.getString(code), locale).format(args);
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        Date d = new GregorianCalendar(2026, Calendar.MARCH, 5).getTime();
        System.out.println(msg("order.shipped", Locale.US, "A-17", d));
        System.out.println(msg("order.shipped", Locale.GERMANY, "A-17", d));
        // No German entry for cart.items: the lookup falls back to the base bundle.
        for (int n : new int[] {0, 1, 1200}) {
            System.out.println(msg("cart.items", Locale.GERMANY, n));
        }
        System.out.println(msg("quote.bad", Locale.US, "milk"));
        System.out.println(msg("quote.good", Locale.US, "milk"));
    }
}
```

```output
Order A-17 shipped on March 5, 2026
Bestellung A-17 versandt am 5. März 2026
You have no items
You have one item
You have 1.200 items
Dont forget {0}
Don't forget milk
```

Read the output line by line. The same code and arguments produce English and German sentences, and the `{1,date,long}` placeholder formats the date in each locale's style. For `cart.items` there is no German entry, so the lookup **falls back** to the base bundle and the English text appears — but the number is still formatted with the German locale, giving `1.200` with a dot as the thousands separator. The `choice` format chooses wording by number, a simple form of pluralization. The last two lines show the classic `MessageFormat` trap: a single apostrophe starts a quoted section, so `Don't forget {0}` loses its apostrophe *and* its placeholder. Writing `''` produces one literal apostrophe.

The program sets the default locale to `Locale.ROOT` so the fallback reaches the base bundle regardless of the machine it runs on; why that matters is explained under the fallback rule below.

### Configuring a MessageSource

In a Spring application the messages live in properties files on the classpath:

```properties title="src/main/resources/messages.properties"
order.shipped=Order {0} shipped on {1,date,long}
cart.empty=Your cart is empty
validation.quantity=Quantity must be at least {0}
```

```properties title="src/main/resources/messages_de.properties"
order.shipped=Bestellung {0} versandt am {1,date,long}
cart.empty=Ihr Warenkorb ist leer
```

Spring Boot auto-configures a `MessageSource` when `messages.properties` exists, using the basename `messages`; change it with `spring.messages.basename=messages,errors`. Boot reads the files as UTF-8 by default (`spring.messages.encoding`). In plain Spring, declare the bean yourself — and it must be named **`messageSource`**, because the context looks it up by that name during refresh:

```java title="I18nConfig.java (plain Spring)"
@Bean
MessageSource messageSource() {
    var ms = new ResourceBundleMessageSource();
    ms.setBasenames("messages");
    ms.setDefaultEncoding("UTF-8");
    ms.setFallbackToSystemLocale(false);
    return ms;
}
```

If no bean named `messageSource` exists, the context installs an empty `DelegatingMessageSource`, and every lookup without a default fails with `NoSuchMessageException`.

Two implementations are common. `ResourceBundleMessageSource` uses the JDK's `ResourceBundle` loading and caches bundles forever. `ReloadableResourceBundleMessageSource` reads files through Spring's `Resource` abstraction, so it can load from `file:` locations outside the JAR and re-read them after `cacheSeconds` — useful when translators update texts without a redeploy.

### Resolving messages

```java title="ShippingNotifier.java"
@Service
class ShippingNotifier {
    private final MessageSource messages;

    ShippingNotifier(MessageSource messages) {
        this.messages = messages;
    }

    String shippedText(String orderId, Instant when, Locale locale) {
        return messages.getMessage("order.shipped",
                new Object[] { orderId, Date.from(when) }, locale);
    }

    String bannerText(Locale locale) {
        return messages.getMessage("promo.banner", null, "", locale);
    }
}
```

There are three `getMessage` forms. `getMessage(code, args, locale)` throws `NoSuchMessageException` if the code is not found in any applicable bundle — the right choice for messages that must exist. `getMessage(code, args, defaultMessage, locale)` returns the default instead. `getMessage(MessageSourceResolvable, locale)` takes an object that carries several candidate codes, arguments and a default; Spring's validation errors are resolvables, which is how a constraint violation becomes a localized message.

Where does the locale come from? In a web request, Spring MVC's `LocaleResolver` determines it — by default from the `Accept-Language` header — and stores it in `LocaleContextHolder`, from which any code on the request thread can read it with `LocaleContextHolder.getLocale()`. In background jobs there is no request, so pass the user's stored locale explicitly.

### Fallback rules and traps

The lookup for `de_DE` tries `messages_de_DE.properties`, then `messages_de.properties`, then — by default — the **system locale's** bundle, then `messages.properties`. The system-locale step surprises people: on a server whose default locale is French, a Spanish user asking for an untranslated code gets French rather than the base text. Setting `fallbackToSystemLocale(false)` (in Boot, `spring.messages.fallback-to-system-locale=false`) makes the base file the only fallback, so behaviour does not depend on the machine.

By default, Spring passes a message through `MessageFormat` only when arguments are supplied. A message with no arguments is returned as written, so `Don't` is fine there, but the same text used with arguments needs `Don''t`. Setting `alwaysUseMessageFormat=true` makes all messages go through `MessageFormat`, so the rule is consistent: always double apostrophes.

Using the message code as the default (`spring.messages.use-code-as-default-message=true`) avoids exceptions for missing keys but shows codes like `order.shipped` to users; it is a development convenience, not a production setting.

## How it works internally

All three services are implemented by `AbstractApplicationContext`, mostly by delegation set up during `refresh()`:

1. `initMessageSource()` looks for a bean named `messageSource`; if found it becomes the delegate for the context's own `getMessage` methods, otherwise an empty `DelegatingMessageSource` is registered. If there is a parent context, messages not found locally are looked up in the parent's source.
2. `initApplicationEventMulticaster()` looks for a bean named `applicationEventMulticaster`, otherwise creates a `SimpleApplicationEventMulticaster`. Defining your own with a `TaskExecutor` is how you make every listener asynchronous.
3. `registerListeners()` registers beans implementing `ApplicationListener`. Events published before this point are queued and delivered once the multicaster exists.
4. After singletons are instantiated, `EventListenerMethodProcessor` scans beans for `@EventListener` methods and registers an `ApplicationListenerMethodAdapter` for each; `@TransactionalEventListener` methods get a `TransactionalApplicationListenerMethodAdapter`, which, when invoked inside a transaction, registers a `TransactionSynchronization` instead of calling the method.
5. `publishEvent` wraps non-`ApplicationEvent` objects in `PayloadApplicationEvent`, asks the multicaster for listeners whose declared type matches (results are cached per event type), and calls them. If the context has a parent, the event is also published to the parent context.

Resource loading needs no refresh step: `AbstractApplicationContext` extends `DefaultResourceLoader`, which handles `classpath:` and URLs itself and calls the overridable `getResourceByPath` for prefixless locations — the reason those depend on the context type. Pattern loading is delegated to a `PathMatchingResourcePatternResolver`.

## Worked example: an order confirmation flow

Putting the three services together: when an order is placed, the confirmation email must be sent only after commit, in the customer's language, using a template from the classpath.

```java title="OrderConfirmation.java"
public record OrderPlaced(String orderId, String email, Locale locale, Instant at) {}

@Service
class OrderService {
    private final OrderRepository orders;
    private final ApplicationEventPublisher events;

    OrderService(OrderRepository orders, ApplicationEventPublisher events) {
        this.orders = orders;
        this.events = events;
    }

    @Transactional
    public void place(Order order, Locale locale) {
        orders.save(order);
        events.publishEvent(new OrderPlaced(order.id(), order.email(), locale, Instant.now()));
    }
}

@Component
class ConfirmationMailer {
    private final MessageSource messages;
    private final String template;
    private final MailClient mail;

    ConfirmationMailer(MessageSource messages, MailClient mail,
                       @Value("classpath:templates/confirmation.html") Resource template)
            throws IOException {
        this.messages = messages;
        this.mail = mail;
        this.template = template.getContentAsString(StandardCharsets.UTF_8);
    }

    @TransactionalEventListener
    void onOrderPlaced(OrderPlaced e) {
        String subject = messages.getMessage("mail.confirmation.subject",
                new Object[] { e.orderId() }, e.locale());
        mail.send(e.email(), subject, template.replace("{{orderId}}", e.orderId()));
    }
}
```

Trace a successful order. `place` begins a transaction, saves, and publishes `OrderPlaced`. Because the listener is transactional and a transaction is active, Spring registers a synchronization and returns at once. `place` returns, the proxy commits, and only then does `onOrderPlaced` run, on the same thread. It resolves the subject in the customer's locale — the locale travels in the event because the listener should not depend on request-scoped state — and sends the mail.

Now the failure cases. If `orders.save` violates a constraint, the transaction rolls back and the listener is never called, so no false confirmation goes out. If the mail server is down, the exception from the listener propagates to the caller of `place`, but the order is already committed — the caller must not report "order failed". A production system would catch and log in the listener, or write an outbox row in the transaction and send asynchronously with retries. If someone calls `place` from a test without a transaction manager, the listener silently does nothing unless `fallbackExecution = true`. And because the template is read with `getContentAsString`, it works both from the IDE and from the packaged JAR.

The Spring code in this lesson was not run here (no Spring runtime was available); it follows Spring Framework 6 and Spring Boot 3 documentation. `ToyEvents` and `I18n` were compiled and run on Java 21.

## In real systems

Events are widely used for decoupling inside a single service: domain events like `OrderPlaced` triggering emails, audit logs and cache eviction. Spring Data can publish events from aggregate roots (`@DomainEvents`), and Spring Modulith builds on transactional events with an event publication registry so that after-commit listeners that fail can be retried. Teams are careful to remember that these events are **in-process**: they disappear if the JVM dies and do not reach other services. Cross-service communication goes through a broker such as Kafka, often fed from an outbox table written in the same transaction.

Resources appear in code that reads SQL scripts, templates, JSON fixtures and certificates; in Boot, much of this is configured by location strings in properties (`spring.sql.init.schema-locations`, `server.ssl.key-store`), which use the same prefixes. `MessageSource` backs validation messages (`ValidationMessages.properties` for Bean Validation, plus Spring's own codes), Thymeleaf's `#{...}` message expressions, and the `detail` text of localized RFC 9457 problem responses ([[c4-problem-details]]).

## Trade-offs and alternatives

| Need | Spring tool | Alternative and when |
|---|---|---|
| Decouple reactions inside one service | `publishEvent` + `@EventListener` | Direct calls, when there is one reaction and coupling is acceptable |
| React only after commit | `@TransactionalEventListener` | Outbox pattern, when the reaction must not be lost |
| Cross-service or durable events | — | A message broker (Kafka, RabbitMQ) |
| Read packaged or external files | `Resource` / `ResourceLoader` | `Class.getResourceAsStream` for one simple classpath file |
| Localized text | `MessageSource` | ICU4J for complex plural and gender rules beyond `choice` |

Synchronous events keep transactional semantics and ordering but couple failure: one slow or failing listener affects the publisher. Async listeners isolate failure but lose transaction context and visibility of errors. Events also make control flow harder to follow — the call graph is no longer visible in the code — so name events after facts ("OrderPlaced"), keep them immutable, and avoid long chains of events triggering events.

## Common mistakes

- **Assuming events are asynchronous.** They run on the publisher's thread; a slow listener slows the request and a throwing listener can roll back the publisher's transaction.
- **Sending emails or messages from a plain `@EventListener` inside a transaction.** They go out even if the transaction rolls back. Use `@TransactionalEventListener`.
- **Publishing a transactional event outside a transaction.** The listener is skipped silently. Publish inside the transaction or set `fallbackExecution = true`.
- **Writing to the database in an after-commit listener without `REQUIRES_NEW`.** The writes are lost (and since Spring 6.1, the misconfiguration fails at startup).
- **Using `getFile()` on classpath resources.** Works in the IDE, fails in the JAR. Use streams.
- **Using `classpath:` with a pattern across several JARs.** Only the first root is searched. Use `classpath*:`.
- **Naming the message source bean something else.** The context only uses a bean named `messageSource`.
- **Single apostrophes in messages with arguments.** `Don't {0}` loses the apostrophe and the placeholder. Write `''`.
- **Letting the server's locale leak into fallbacks.** Disable fallback to the system locale.

## Interview perspective

**"Are Spring events synchronous or asynchronous?"** Synchronous by default: the multicaster calls listeners on the publisher's thread, exceptions propagate, and listeners share the transaction. Strong answers mention the options for async (`@Async`, an executor on the multicaster) and what you lose.

**"How do you send an email only after a transaction commits?"** `@TransactionalEventListener` with the default `AFTER_COMMIT` phase. Follow-ups: what if there is no transaction (`fallbackExecution`), what if the listener needs to write (`REQUIRES_NEW`), and what if the email must not be lost (outbox).

**"What is the difference between `classpath:` and `classpath*:`?"** The first returns the first match; the second searches all classpath roots and is needed for patterns spanning JARs.

**"Why does `getFile()` fail in production?"** Resources inside a JAR are not files. Read via streams.

**"How does Spring pick the language for a message?"** The locale passed to `getMessage`, which in MVC comes from the `LocaleResolver` (by default `Accept-Language`), with fallback from specific to general bundles, possibly via the system locale, to the base file.

## Practice

1. In `ToyEvents`, wrap each listener call in a try/catch that logs and continues, modelling a multicaster `ErrorHandler`. Predict the new output, run it, and explain what this would mean for a transaction in Spring.
2. Write a listener that should record an audit row after a payment commits. Give its annotations, including the transaction propagation, and explain why each is needed.
3. Add a `cart.items` entry to `Messages_de` in `I18n` with German wording, and a message that needs a literal apostrophe and an argument. Verify the output.
4. A service loads `classpath:db/migrations/*.sql` and finds scripts from only one of its three modules. Explain why and fix the location.

```quiz
Q: Inside a `@Transactional` method, `publishEvent(new OrderPlaced(...))` is called, and a plain `@EventListener` for `OrderPlaced` throws a `RuntimeException`. What happens by default?
- [ ] The exception is logged and the method continues
- [ ] The listener runs on another thread, so the method is unaffected
- [x] The exception propagates out of `publishEvent`, and the transaction rolls back unless the caller catches it
- [ ] The event is retried until the listener succeeds
> The default multicaster calls listeners synchronously on the publisher's thread, so a listener's exception is thrown from `publishEvent` itself. Unhandled, it leaves the `@Transactional` method and triggers a rollback. Logging-and-continuing requires an `ErrorHandler`, async requires `@Async` or an executor, and Spring has no built-in retry for events.
```

```quiz
Q: A `@TransactionalEventListener` (default settings) never fires in a scheduled job, although the event is clearly published. What is the most likely cause?
- [ ] `AFTER_COMMIT` listeners only work in web requests
- [x] The event is published outside any transaction, and without `fallbackExecution = true` the listener is skipped
- [ ] Transactional listeners must return a value
- [ ] The listener needs `@Async`
> Transactional listeners are bound to a transaction phase; with no active transaction there is no commit to wait for, so the default behaviour is not to call the listener at all. `fallbackExecution = true` runs it immediately in that case. Web requests, return values and `@Async` are unrelated.
```

```quiz
Q: Which code works both in the IDE and when the application runs from a packaged JAR?
- [ ] `new File("src/main/resources/templates/a.html")`
- [ ] `resource.getFile()` on `classpath:templates/a.html`
- [x] `resource.getContentAsString(UTF_8)` on `classpath:templates/a.html`
- [ ] `Paths.get("templates/a.html")`
> Inside a JAR, a classpath resource is a ZIP entry, not a file, so anything that needs a `java.io.File` or a filesystem `Path` fails there even if it worked in the IDE. Reading through the resource's stream works for both.
```

## Quick revision {#quick-revision}

- `ApplicationContext` implements `ApplicationEventPublisher`, `ResourcePatternResolver` (a `ResourceLoader`) and `MessageSource`.
- Events: any object (Spring 4.2+; wrapped in `PayloadApplicationEvent`); prefer immutable records named as facts. Inject `ApplicationEventPublisher`.
- Default multicaster: **synchronous**, publisher's thread, same transaction; exception propagates and skips remaining listeners. Async via `@Async` + `@EnableAsync`, or an executor on `applicationEventMulticaster`.
- Built-in: `ContextRefreshedEvent` (may fire more than once), `ContextClosedEvent`, Boot `ApplicationReadyEvent`.
- `@EventListener`: parameter type filters; `condition` SpEL; `@Order`; non-null return value published as a new event.
- `@TransactionalEventListener`: `AFTER_COMMIT` (default), `AFTER_ROLLBACK`, `AFTER_COMPLETION`, `BEFORE_COMMIT`; skipped without a transaction unless `fallbackExecution = true`; writes need `REQUIRES_NEW` (Spring 6.1+ enforces); failures cannot undo the commit — use an outbox for reliability.
- `Resource`: `exists`, `getInputStream`, `getContentAsString` (6.0+), `getFile` only for real files. Prefixes `classpath:`, `file:`, `https:`; no prefix = context-dependent. `classpath*:` + patterns searches every root.
- `MessageSource`: bean name `messageSource`; Boot auto-config with `messages.properties`, `spring.messages.basename`. `getMessage(code,args,locale)` throws `NoSuchMessageException`; default-message overload; `MessageSourceResolvable`.
- Fallback `de_DE` → `de` → system locale (disable it) → base. `MessageFormat` only when args given (unless `alwaysUseMessageFormat`); double apostrophes `''`. Locale from `LocaleResolver`/`LocaleContextHolder`.

## Key takeaways {#key-takeaways}

- Spring events decouple publishers from reactions, but by default they are synchronous calls that share the thread, the transaction and the failures.
- Use `@TransactionalEventListener` for side effects that must reflect committed data, and remember it is skipped without a transaction and cannot undo a commit.
- Events are in-process and lost on a crash; durable or cross-service events need an outbox and a broker.
- Load files through `Resource` with explicit prefixes and read them as streams, so code behaves the same in the IDE and in a JAR.
- `MessageSource` maps codes to localized text with `ResourceBundle` fallback and `MessageFormat` formatting; disable system-locale fallback and double apostrophes in messages with arguments.
