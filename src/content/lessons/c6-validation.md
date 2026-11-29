---
summary: Validation stops bad input at the edge of your application, before it reaches business logic or the database. You will learn how Jakarta Bean Validation and Spring work together, when to use @Valid or @Validated, how to write custom and cross-field constraints, how groups and method validation work, how to turn failures into field-level errors clients can act on, and how Spring converts raw request strings into typed values.
difficulty: intermediate
minutes: 70
objectives:
  - Explain how Jakarta Bean Validation, Hibernate Validator and Spring MVC cooperate to validate a request
  - Choose between @Valid and @Validated and predict which exception each failure produces
  - Apply the built-in constraints correctly, including how each treats null, empty and whitespace values
  - Implement a custom field constraint and a cross-field class-level constraint
  - Use validation groups and method validation without the common proxy and group pitfalls
  - Debug type-conversion and binding failures using Converter, Formatter and DataBinder
---

## Introduction

Every value that arrives over HTTP is untrusted. A sign-up request may have an empty email, a 10,000-character name, a negative quantity or a date in the wrong format. If that data reaches the service layer, each method has to defend itself with `if` checks, the checks drift apart, and sooner or later bad data reaches the database or crashes a calculation.

**Validation** is checking input against rules before acting on it. In a Spring Boot API it happens in two stages. First, **data binding** turns raw request text into Java values: JSON into a DTO, `"25"` into an `int`, `"2026-03-09"` into a `LocalDate`. If that fails, the input is not even well-formed. Second, **constraint validation** checks the bound values against declared rules: this field is required, that number is at least 1, this string looks like an email.

Spring Boot uses a standard for the second stage, **Jakarta Bean Validation**, so rules are written as annotations on the DTO (`@NotBlank`, `@Email`, `@Size`) rather than as hand-written checks. Annotate a controller parameter with `@Valid`, and Spring validates the object before your method runs, collecting every violation at once so the client can fix all its mistakes in one round trip.

This lesson covers the specification and its annotations, how Spring triggers it, custom rules, groups, validation on any Spring bean method, how to read errors, and the conversion machinery that runs before validation.

## Before you start

- **DTOs** — validation rules live on request DTOs, not entities. See [[c6-dtos]], especially [[c6-request-response-dtos]].
- **Controllers and parameter binding** — `@RequestBody`, `@RequestParam`, `@PathVariable`. See [[c6-rest-controllers]] and [[c6-path-query-header-binding]].
- **Annotations** — how annotations and their attributes are declared. See [[c1-annotations]].
- **Spring proxies** — needed for method validation. See [[c5-proxies]] and [[c5-self-invocation]].

## The intuition

Picture an airport. At check-in, staff confirm your booking exists and your passport is valid: structural checks that need nothing but the documents in front of them. Later, at the gate, the airline checks whether the flight still has a seat for you: a business check that needs live data. Nobody would move the passport check to the gate, and the check-in desk cannot know about seat availability.

Bean Validation is the check-in desk. It answers questions you can decide by looking at the request alone: is this field present, the right length, the right format? Business rules that need the database or the current state of the system, such as "this email is not already registered" or "the account has enough balance", belong in the service layer. Keeping that split clear is half of using validation well.

```mermaid title="Where binding and validation happen"
flowchart TD
  A["HTTP request"] --> B["Binding: Jackson or DataBinder"]
  B -->|"bad JSON or type"| E1["400: HttpMessageNotReadable or TypeMismatch"]
  B --> C["Bean Validation on the DTO"]
  C -->|"violations"| E2["400: MethodArgumentNotValidException"]
  C --> D["Controller method"]
  D --> S["Service: business rules"]
  S -->|"rule broken"| E3["409 or 422 from your own exception"]
```

## Jakarta Bean Validation {#c6-jakarta-validation}

**Jakarta Bean Validation** is a specification (formerly Java EE's "Bean Validation", JSR 380) that defines a standard way to declare rules as annotations on Java types and to check objects against them. The specification lives in the `jakarta.validation` package. It is only an API; the implementation everyone uses is **Hibernate Validator**, which is unrelated to Hibernate ORM apart from the name and organisation.

Spring Boot 3 uses Jakarta Validation 3.0 with Hibernate Validator 8. (Spring Boot 2 used the older `javax.validation` package; code moving to Boot 3 must change those imports.) Validation is not included in `spring-boot-starter-web`; add it explicitly:

```xml title="pom.xml"
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
```

Without this starter, the annotations may still compile (if the API jar is present transitively) but nothing enforces them. That is a silent failure worth remembering: if invalid requests sail through, check the dependency first.

### The core pieces

- A **constraint** is an annotation such as `@NotBlank` together with the logic that checks it.
- A **constraint validator** is the class implementing that logic, `ConstraintValidator<A, T>`.
- A **`Validator`** is the engine: `validator.validate(object)` returns a `Set<ConstraintViolation<T>>`, empty if the object is valid.
- A **constraint violation** describes one failure: the property path (`email`, `items[0].quantity`), the invalid value, and an interpolated message.

Spring Boot auto-configures a `LocalValidatorFactoryBean`, which is both a Jakarta `Validator` and a Spring `Validator`. You rarely call it yourself, but you can inject it, which is handy in tests:

```java title="ValidatorExample.java"
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Comparator;

public class ValidatorExample {
    record CreateUserRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 2, max = 50) String displayName) {}

    public static void main(String[] args) {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        var violations = validator.validate(new CreateUserRequest("not-an-email", "A"));
        violations.stream()
            .sorted(Comparator.comparing(v -> v.getPropertyPath().toString()))
            .forEach(v -> System.out.println(v.getPropertyPath() + ": " + v.getMessage()));
    }
}
```

```output
displayName: size must be between 2 and 50
email: must be a well-formed email address
```

This program needs Hibernate Validator and an Expression Language implementation on the classpath (`spring-boot-starter-validation` provides both); it was not run while writing this lesson, and the output shows Hibernate Validator's default English messages. The violations come back as an unordered `Set`, so the code sorts them by path to make the output stable. Notice that both fields were checked: validation collects every violation rather than stopping at the first.

### Records and nested objects

Constraints on record components apply to the generated fields, so annotated records work as validated DTOs. Validation does **not** descend into nested objects automatically. To validate an `Address` inside `CreateCustomerRequest`, mark the component `@Valid`; to validate each element of a list, write `List<@Valid OrderLine> lines`. This is called **cascaded validation**.

```java title="Cascading.java"
record OrderLine(@NotBlank String sku, @Positive int quantity) {}

record CreateOrderRequest(
    @NotNull @Valid Address shippingAddress,
    @NotEmpty List<@Valid OrderLine> lines) {}
```

Without the inner `@Valid`, an `OrderLine` with quantity `-5` would pass, because only the list itself (non-empty) is checked.

### Messages

Each constraint has a `message` attribute, by default a key such as `{jakarta.validation.constraints.NotBlank.message}` resolved from Hibernate Validator's bundled `ValidationMessages.properties`. You can override the message inline (`@NotBlank(message = "Email is required")`), or put your own `ValidationMessages.properties` on the classpath. Messages can reference attributes: `{min}` and `{max}` in the `@Size` message are replaced with the annotation's values. Spring additionally lets you resolve messages through its `MessageSource` for localisation ([[c5-messagesource]]).

## @Valid vs @Validated {#c6-valid-vs-validated}

Two annotations trigger validation, and they come from different places. **`@Valid`** (`jakarta.validation.Valid`) is part of the specification. **`@Validated`** (`org.springframework.validation.annotation.Validated`) is Spring's own. They overlap, but each has a job the other cannot do.

### `@Valid`: validate this object, and cascade

On a controller parameter, `@Valid` tells Spring MVC to validate the argument after binding:

```java title="UserController.java"
@RestController
@RequestMapping("/users")
class UserController {
    private final UserService service;

    UserController(UserService service) { this.service = service; }

    @PostMapping
    ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
        UserResponse created = service.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
```

If any constraint fails, Spring throws `MethodArgumentNotValidException` before `create` runs, and the default handling returns `400 Bad Request`. Forget the `@Valid` and the annotations on `CreateUserRequest` are ignored entirely; this is the single most common validation bug.

`@Valid` is also the cascade marker inside DTOs, as shown above. It cannot select groups.

### `@Validated`: groups, and method validation on beans

`@Validated` does two things `@Valid` cannot:

1. **On a parameter, it can name validation groups**: `@Validated(OnCreate.class) @RequestBody UserRequest r` validates only constraints in the `OnCreate` group (see [[c6-validation-groups]]). Without groups, it behaves like `@Valid` on a parameter.
2. **On a class, it turns on method validation** for that Spring bean. Spring Boot registers a `MethodValidationPostProcessor`, which wraps `@Validated` beans in an AOP proxy that checks constraints on method parameters and return values (see [[c6-method-validation]]).

`@Validated` does not cascade into nested fields; inside DTOs you always use `@Valid`.

### Constraints directly on controller parameters

Since Spring Framework 6.1 (Spring Boot 3.2), Spring MVC has **built-in method validation**: if a controller method has constraint annotations directly on its parameters, such as `@RequestParam @Min(1) int page`, MVC validates them without any `@Validated` on the class. Failures raise `HandlerMethodValidationException`, which is handled as `400 Bad Request`.

Before 6.1, those parameter constraints worked only if the controller class was annotated `@Validated`, and failures came from the AOP proxy as `ConstraintViolationException`, which Spring MVC does not map to 400 by default, so clients got `500` unless you added a handler. Much existing code and many older tutorials still use that style. On 6.1+, Spring's documentation recommends not adding `@Validated` at the class level of controllers, because it causes validation through both mechanisms.

| Situation | Annotation | Failure exception (Spring 6.1+) | Default status |
|---|---|---|---|
| `@RequestBody` DTO | `@Valid` or `@Validated` on the parameter | `MethodArgumentNotValidException` | 400 |
| `@ModelAttribute` / form object | `@Valid` | `MethodArgumentNotValidException` (a `BindException`) | 400 |
| `@RequestParam @Min(1) int page` | none needed (built-in) | `HandlerMethodValidationException` | 400 |
| Parameter on a `@Service` method | `@Validated` on the class | `ConstraintViolationException` | 500 unless handled |
| Nested object inside a DTO | `@Valid` on the field | reported with the outer object | — |

> [!INTERVIEW] The short answer
> `@Valid` is the standard: it triggers validation of an argument and cascades into nested objects. `@Validated` is Spring's: it adds group selection and, on a class, enables proxy-based method validation for any bean.

## Built-in Constraint Annotations {#c6-constraint-annotations}

Jakarta Validation ships a set of constraints in `jakarta.validation.constraints`. Most are straightforward; the subtle part is how each treats `null`, empty strings and whitespace, because that is where bugs hide.

### The null rule

**Almost every constraint considers `null` valid.** `@Size(min = 2)` on a `null` string passes; `@Email` on `null` passes; `@Min(1)` on a `null` `Integer` passes. This is deliberate: it keeps "is it present?" separate from "is it well-formed?", so an optional field can be validated only when supplied. If a field is required, combine a presence constraint with the format constraint: `@NotNull @Min(1) Integer quantity`.

### Presence constraints

| Constraint | Rejects | Applies to |
|---|---|---|
| `@NotNull` | `null` | Any type |
| `@NotEmpty` | `null`, and length or size 0 | Strings, collections, maps, arrays |
| `@NotBlank` | `null`, empty, and whitespace-only | Strings (char sequences) |

For text fields that a person fills in, `@NotBlank` is almost always right: `"   "` passes `@NotEmpty` but is not a meaningful name. For collections, `@NotEmpty` means "at least one element".

### Size and number constraints

- `@Size(min, max)` checks the length of a string or the size of a collection, map or array.
- `@Min` and `@Max` take a `long` and work on integer types and `BigDecimal`/`BigInteger`. They are not reliable for `double` and `float`, because of rounding, which the specification calls out.
- `@DecimalMin("0.01")` and `@DecimalMax` take string values, so they can express decimal bounds precisely, with an `inclusive` flag.
- `@Positive`, `@PositiveOrZero`, `@Negative`, `@NegativeOrZero` express sign without magic numbers.
- `@Digits(integer = 10, fraction = 2)` limits digits before and after the decimal point, useful for money columns.

### Format constraints

- `@Email` checks the general shape of an address. It is permissive: Hibernate Validator accepts `user@localhost`, because a domain without a dot is technically valid. Add a `@Pattern` or a custom constraint if you need a dot in the domain, and remember that the only real proof an email works is sending to it.
- `@Pattern(regexp = "[A-Z]{3}-\\d{4}")` must match the **whole** string, not a part of it. Note the doubled backslash in the Java string literal.

### Time and boolean constraints

`@Past`, `@PastOrPresent`, `@Future` and `@FutureOrPresent` compare `java.time` values (and legacy `Date`) against the current time from the validator's clock. `@AssertTrue` and `@AssertFalse` check booleans; `@AssertTrue` on a method like `isEndAfterStart()` is a quick way to express a cross-field rule, though a custom class-level constraint ([[c6-custom-constraints]]) reports the error on a specific field and is reusable.

### A realistic DTO

```java title="CreateProductRequest.java"
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

record CreateProductRequest(
    @NotBlank @Pattern(regexp = "[A-Z]{3}-\\d{4}") String sku,
    @NotBlank @Size(max = 120) String name,
    @NotNull @DecimalMin("0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
    @PositiveOrZero int stock,
    @FutureOrPresent LocalDate availableFrom,          // optional: null is allowed
    @Size(max = 10) List<@NotBlank @Size(max = 30) String> tags) {}
```

Read it field by field. `sku` is required and must match exactly three capitals, a hyphen and four digits. `price` is required, at least one cent, with at most two decimal places. `stock` is a primitive `int`, so it can never be null; if the client omits it, Jackson sets 0, which `@PositiveOrZero` accepts. That is a design choice to be aware of: use `Integer` with `@NotNull` if "missing" must be an error. `availableFrom` is optional, and only checked when present. `tags` may be absent, has at most ten entries, and each entry is checked through a container element constraint.

Hibernate Validator adds further constraints in `org.hibernate.validator.constraints`, such as `@Length`, `@Range`, `@URL` and `@UUID`. They work well, but tie your DTOs to that implementation.

> [!MISTAKE] Constraints on the entity instead of the DTO
> Putting `@NotBlank` on a JPA entity does validate before Hibernate writes it (Hibernate ORM integrates Bean Validation), but that happens at flush time, deep in the service, with a `ConstraintViolationException` instead of a 400 with field errors. Validate request DTOs at the controller; entity constraints are a last line of defence, not the API's validation.

## Custom Constraints {#c6-custom-constraints}

When no built-in constraint fits, you write your own. A **custom constraint** is an annotation you declare plus a `ConstraintValidator` that implements the check. Once written, it is used exactly like `@NotBlank`, and it reports violations in the same format.

### A field constraint

Suppose order references must be a company prefix followed by a checksum digit. Declare the annotation:

```java title="OrderReference.java"
import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.*;

@Documented
@Constraint(validatedBy = OrderReferenceValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT,
         ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface OrderReference {
    String message() default "must be a valid order reference";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
    String prefix() default "ORD";
}
```

The specification requires three attributes on every constraint: `message`, `groups` and `payload`. Leave them out and the validator rejects the annotation at runtime with a `ConstraintDefinitionException`. `@Constraint(validatedBy = ...)` links to the implementation, `RUNTIME` retention lets the validator see the annotation, and the `@Target` list decides where it may be placed (`TYPE_USE` allows `List<@OrderReference String>`). Extra attributes such as `prefix` configure the check.

Now the validator:

```java title="OrderReferenceValidator.java"
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class OrderReferenceValidator implements ConstraintValidator<OrderReference, String> {
    private String prefix;

    @Override
    public void initialize(OrderReference annotation) {
        this.prefix = annotation.prefix() + "-";
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;                  // presence is @NotNull's job, not ours
        }
        if (!value.startsWith(prefix) || value.length() != prefix.length() + 6) {
            return false;
        }
        String digits = value.substring(prefix.length());
        if (!digits.chars().allMatch(Character::isDigit)) {
            return false;
        }
        int sum = 0;
        for (int i = 0; i < 5; i++) {
            sum += digits.charAt(i) - '0';
        }
        return sum % 10 == digits.charAt(5) - '0';
    }
}
```

`initialize` runs once per constraint usage and reads the annotation's attributes. `isValid` runs for every value and must be thread-safe, since one validator instance can be shared. Returning `true` for `null` follows the convention from the previous section, so the constraint composes with `@NotNull`. With the default prefix, `"ORD-123455"` is valid (1+2+3+4+5 = 15, last digit 5) and `"ORD-123456"` is not.

In Spring, constraint validators are created through a factory that supports dependency injection, so a validator can have constructor-injected beans. That makes it possible to write a database-backed `@UniqueEmail`, but think twice: it couples validation to the database, runs a query for every validation, and still races with concurrent inserts. A unique index plus handling the constraint-violation error in the service is the reliable solution, with the query check as an optional early, friendlier message.

### A cross-field (class-level) constraint

Rules that involve two fields, such as "end date must be after start date", cannot live on one field, because a field validator only sees its own value. Put the constraint on the type:

```java title="DateRangeConstraint.java"
@Documented
@Constraint(validatedBy = ValidDateRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@interface ValidDateRange {
    String message() default "must be after start date";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}

@ValidDateRange
record BookingRequest(@NotNull LocalDate start, @NotNull LocalDate end) {}

class ValidDateRangeValidator implements ConstraintValidator<ValidDateRange, BookingRequest> {
    @Override
    public boolean isValid(BookingRequest r, ConstraintValidatorContext ctx) {
        if (r.start() == null || r.end() == null || r.end().isAfter(r.start())) {
            return true;                  // missing dates are reported by @NotNull
        }
        ctx.disableDefaultConstraintViolation();
        ctx.buildConstraintViolationWithTemplate(ctx.getDefaultConstraintMessageTemplate())
           .addPropertyNode("end")
           .addConstraintViolation();
        return false;
    }
}
```

These declarations need the same imports as the previous two files plus `java.time.LocalDate` and `jakarta.validation.constraints.NotNull`. By default a class-level violation is reported against the object itself, with an empty property path, which a front end cannot attach to an input box. The three `ctx` calls replace the default violation with one attached to the `end` property, so the client sees `end: must be after start date`. The validator is typed to `BookingRequest`; to reuse it across DTOs, have them implement a small interface such as `HasDateRange` and type the validator to that.

### Composing constraints

A constraint can also be built from other constraints, with no validator class at all:

```java title="Sku.java"
@NotBlank
@Pattern(regexp = "[A-Z]{3}-\\d{4}")
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
@interface Sku {
    String message() default "must be a valid SKU";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

Now `@Sku String sku` replaces the two-annotation combination everywhere, and the format is defined once. Each composing constraint reports its own violation unless you add `@ReportAsSingleViolation`.

## Validation Groups {#c6-validation-groups}

A **validation group** is a label, written as an empty Java interface, that lets you apply a subset of constraints in a given situation. Every constraint has a `groups` attribute; when validation runs, only constraints belonging to the requested groups are checked.

The classic use case is one DTO for both create and update where the rules differ: on create the `id` must be absent, on update it must be present.

```java title="Groups.java"
interface OnCreate {}
interface OnUpdate {}

record ProductRequest(
    @Null(groups = OnCreate.class) @NotNull(groups = OnUpdate.class) Long id,
    @NotBlank String name) {}

@RestController
@RequestMapping("/products")
class ProductController {
    @PostMapping
    ProductResponse create(@Validated(OnCreate.class) @RequestBody ProductRequest r) { ... }

    @PutMapping
    ProductResponse update(@Validated(OnUpdate.class) @RequestBody ProductRequest r) { ... }
}
```

(The `...` bodies are omitted; this is a sketch.) `@Validated` is required here because `@Valid` cannot name groups.

### The Default group trap

A constraint with no `groups` attribute belongs to the group `jakarta.validation.groups.Default`. When you request `OnCreate`, **only** `OnCreate` constraints run, not `Default` ones. In the code above, the `@NotBlank` on `name` is silently skipped on both endpoints. This is the most common group bug, and it fails open: invalid names are accepted.

There are two fixes. Request both groups, `@Validated({OnCreate.class, Default.class})`, or make your groups extend `Default`:

```java title="GroupsFixed.java"
import jakarta.validation.groups.Default;

interface OnCreate extends Default {}
interface OnUpdate extends Default {}
```

Requesting a group also runs every group it extends, so `OnCreate` now includes the ungrouped constraints. Teams usually prefer this, because it cannot be forgotten at a call site.

### Ordering with `@GroupSequence`

Groups are normally validated together. A **group sequence** validates them in order and stops at the first group with a violation. That is useful when an expensive check (a custom constraint that calls a service) should run only after cheap structural checks pass:

```java title="Sequence.java"
interface Cheap {}
interface Expensive {}

@GroupSequence({Cheap.class, Expensive.class})
interface OrderedChecks {}
```

Validating with `@Validated(OrderedChecks.class)` checks `Cheap` constraints first and skips `Expensive` ones if any fail. Placing `@GroupSequence` on the DTO class itself redefines that class's Default group, which is powerful but surprising to readers; prefer a named sequence interface.

### Groups versus separate DTOs

Groups solve a real problem, but the earlier lesson on [[c6-request-response-dtos]] recommends a different answer to the same problem: separate `CreateProductRequest` and `UpdateProductRequest` types. Separate DTOs need no groups, cannot hit the Default trap, document each endpoint precisely, and let each type carry exactly its fields. Use groups when DTOs are genuinely shared and the differences are small, or for ordering with sequences. For PATCH endpoints, where every field is optional, a dedicated DTO with format-only constraints (no `@NotNull`) is clearer than a `OnPatch` group.

## Method Validation {#c6-method-validation}

**Method validation** applies constraints to the parameters and return value of a method, not just to the fields of an object. It lets a service declare its own preconditions, `@NotNull @Positive Long id`, and have them enforced on every call, whoever the caller is.

### Turning it on for a bean

Annotate the class with `@Validated`, then put constraints on method parameters and the return type:

```java title="InventoryService.java"
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.validation.annotation.Validated;

@Service
@Validated
public class InventoryService {

    public @NotNull StockLevel reserve(@NotBlank String sku, @Positive int quantity) {
        // ... reserve stock, return the new level
        return new StockLevel(sku, 0);
    }

    public void importBatch(@Valid @NotEmpty List<StockUpdate> updates) {
        // @Valid cascades into each element's own constraints
    }
}
```

This is a fragment: `StockLevel` and `StockUpdate` are your own records, and `java.util.List` is imported. Spring Boot auto-configures a `MethodValidationPostProcessor`, which finds beans annotated `@Validated` and wraps them in an AOP proxy ([[c5-aop]]). When another bean calls `inventoryService.reserve("", 0)`, the proxy validates the arguments first and throws `jakarta.validation.ConstraintViolationException` with two violations; the method body never runs. On return, it validates the result against `@NotNull`.

### How it works, and the proxy rules

Because method validation runs in a proxy, it follows the same rules as `@Transactional`:

- **Self-invocation is not validated.** If `importBatch` calls `this.reserve(...)`, the call goes straight to the object, not through the proxy, so no validation happens. See [[c5-self-invocation]].
- **Private methods are not intercepted**, and final methods cannot be overridden by the CGLIB proxy ([[c5-final-methods-aop]]).
- **Only Spring beans are covered.** An object created with `new` has no proxy.

There is also an inheritance rule from the specification: a method that overrides or implements another must not **strengthen** parameter constraints. If an interface declares `reserve(String sku, int quantity)` without constraints, the implementation may not add `@NotBlank` to `sku`; Hibernate Validator throws a `ConstraintDeclarationException`. Declare parameter constraints on the interface, where callers can see them. Return-value constraints may be added in subtypes, because that only strengthens the guarantee to callers.

### Error handling

`ConstraintViolationException` from a service is not one of the exceptions Spring MVC maps to 400, so by default the client gets `500 Internal Server Error`. That is arguably right when the service is called by your own code (a bad argument there is a programming error), and wrong if the invalid value came straight from the client. If clients can trigger it, add an `@ExceptionHandler(ConstraintViolationException.class)` in your `@RestControllerAdvice` that maps it to 400, as covered in [[c6-exception-handling]].

### Controllers and configuration

Controllers on Spring Framework 6.1+ get method validation built in (see [[c6-valid-vs-validated]]), raising `HandlerMethodValidationException` instead, which Spring maps to 400. Method validation also applies to configuration: `@ConfigurationProperties` classes annotated `@Validated` are validated at startup, so a missing or out-of-range setting fails the application immediately instead of at first use ([[c6-config-validation]]).

> [!TIP] Validate at the edge, assert in the core
> Use DTO validation for client input, and method validation for contracts between your own components. Do not repeat every DTO rule on service methods; duplicate rules drift, and the client error should come from the controller with field-level detail.

## BindingResult & Field Errors {#c6-bindingresult}

**`BindingResult`** is Spring's container for the outcome of binding and validating one object. It holds the target object plus a list of errors, each tied either to a field (a `FieldError`) or to the object as a whole (an `ObjectError`). Spring's validation exceptions carry one, and you can also ask Spring to hand it to your method directly.

### Receiving it as a parameter

Declare a `BindingResult` (or its parent interface `Errors`) **immediately after** the validated parameter, and Spring stops throwing; it puts the errors into the object and calls your method anyway:

```java title="BindingResultController.java"
@PostMapping("/users")
ResponseEntity<?> create(@Valid @RequestBody CreateUserRequest request, BindingResult result) {
    if (result.hasErrors()) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fe : result.getFieldErrors()) {
            errors.putIfAbsent(fe.getField(), fe.getDefaultMessage());
        }
        return ResponseEntity.badRequest().body(errors);
    }
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
}
```

The position matters. If anything sits between `@Valid` parameter and `BindingResult`, Spring cannot associate them and fails with an `IllegalStateException` at request time. This style is traditional in server-rendered form applications, where the controller redisplays the form with errors beside each input. For JSON APIs it scatters error handling across every controller, so most APIs omit `BindingResult` and handle the exception centrally instead.

### Handling the exception centrally

`MethodArgumentNotValidException` exposes the same data through `getBindingResult()`. One `@RestControllerAdvice` can turn every validation failure into a consistent response:

```java title="ValidationErrorHandler.java"
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
class ValidationErrorHandler {
    record FieldViolation(String field, Object rejectedValue, String message) {}
    record ValidationErrorResponse(String error, List<FieldViolation> violations) {}

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    ValidationErrorResponse onInvalid(MethodArgumentNotValidException ex) {
        var violations = ex.getBindingResult().getFieldErrors().stream()
            .map(fe -> new FieldViolation(fe.getField(), fe.getRejectedValue(),
                                          fe.getDefaultMessage()))
            .toList();
        return new ValidationErrorResponse("validation_failed", violations);
    }
}
```

For a body of `{"email":"not-an-email","displayName":"A"}` against the `CreateUserRequest` used earlier, this handler produces a response like the following (the order of violations is not guaranteed, because Bean Validation reports them as a set):

```json title="Response body (400)"
{
  "error": "validation_failed",
  "violations": [
    { "field": "email", "rejectedValue": "not-an-email",
      "message": "must be a well-formed email address" },
    { "field": "displayName", "rejectedValue": "A",
      "message": "size must be between 2 and 50" }
  ]
}
```

Be careful with `rejectedValue`: echoing it back is helpful for most fields and harmful for a password or card number. Filter sensitive fields, or omit the value. Many teams use the standard Problem Details format instead of a custom shape ([[c6-problemdetail]]); [[c6-validation-error-contract]] covers the design of the error contract in depth.

### What a `FieldError` contains

| Accessor | Meaning | Example |
|---|---|---|
| `getField()` | Property path | `email`, `lines[0].quantity` |
| `getRejectedValue()` | The value that failed | `"not-an-email"` |
| `getDefaultMessage()` | Interpolated constraint message | `must be a well-formed email address` |
| `getCode()` | Constraint name | `Email` |
| `getCodes()` | Message codes from most to least specific | `Email.createUserRequest.email`, `Email.email`, `Email.java.lang.String`, `Email` |

The **message codes** let you localise or customise messages through Spring's `MessageSource` without touching the DTO: define `Email.createUserRequest.email=Please enter a valid email` in `messages.properties`, and resolve errors through the message source in your handler. `getGlobalErrors()` returns the object-level errors, such as a class-level constraint that did not attach a property node.

### Adding your own errors

Since `BindingResult` is just a container, code can add errors too: `result.rejectValue("email", "Taken", "is already registered")` adds a field error, and `result.reject(...)` adds a global one. This is how form-based applications merge business-rule failures into the same error display. In a JSON API, a service usually throws a domain exception instead, mapped to `409 Conflict` or `422 Unprocessable Content`.

## Converter, Formatter & DataBinder {#c6-type-conversion}

Before any constraint runs, Spring has to turn text into typed values. A query string `?page=2&from=2026-03-09` arrives as strings, but your method wants `int page` and `LocalDate from`. **Type conversion** is that step, and Spring has three cooperating pieces for it: `Converter`, `Formatter` and `DataBinder`.

An important boundary first: this machinery handles **request parameters, path variables, headers and form or `@ModelAttribute` objects**. A `@RequestBody` JSON body is converted by Jackson ([[c6-jackson-binding]]), not by these converters. Registering a `Converter<String, Money>` does not change how `Money` is read from JSON.

### `Converter<S, T>`

A **`Converter`** converts one type into another, with no locale and no reverse direction. Spring ships many (string to number, enum, `UUID`, `boolean`, collections) behind a `ConversionService`. You add your own for domain types:

```java title="StringToSkuConverter.java"
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

record Sku(String value) {}

@Component
class StringToSkuConverter implements Converter<String, Sku> {
    @Override
    public Sku convert(String source) {
        String normalised = source.trim().toUpperCase();
        if (!normalised.matches("[A-Z]{3}-\\d{4}")) {
            throw new IllegalArgumentException("Invalid SKU: " + source);
        }
        return new Sku(normalised);
    }
}
```

Spring Boot automatically registers `Converter`, `GenericConverter` and `Formatter` beans with MVC's conversion service, so `@GetMapping("/products/{sku}") ProductResponse get(@PathVariable Sku sku)` now works. Without Boot, register it in `WebMvcConfigurer.addFormatters(FormatterRegistry registry)`. If `convert` throws, Spring wraps the failure in a `MethodArgumentTypeMismatchException` (for a `@RequestParam` or `@PathVariable`), which it maps to `400 Bad Request`. That is a binding failure, so no constraint validation runs for that parameter.

### `Formatter<T>`

A **`Formatter`** converts in both directions between a type and its text form, and receives the user's `Locale`: `parse(String, Locale)` and `print(T, Locale)`. That fits values whose text form is a matter of presentation, such as numbers, dates and money, especially in server-rendered pages that both read and display them. For the common cases you do not write one: annotations select built-in formatters.

```java title="ReportController.java"
@GetMapping("/reports")
List<ReportRow> report(
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
        @RequestParam(defaultValue = "1") @Min(1) int page) {
    return service.report(from, page);
}
```

`@DateTimeFormat(iso = ISO.DATE)` parses `2026-03-09`; `@NumberFormat` does the same for numbers and currencies. Spring Boot can also set application-wide formats with `spring.mvc.format.date`, `spring.mvc.format.date-time` and `spring.mvc.format.time`. A value like `from=09/03/2026` fails conversion and returns 400 before the method runs; `page=0` converts fine and then fails `@Min(1)` through built-in method validation. Two different failures, two different exceptions, which is why an error handler must cover both.

### `DataBinder`

The **`DataBinder`** applies request parameters to an object, typically a `@ModelAttribute` (the default for non-simple method parameters without `@RequestBody`). For a `GET /products?category=books&maxPrice=20` bound to `ProductFilter`, the binder creates the object, converts each parameter using the conversion service, assigns it, records any conversion failures in a `BindingResult`, and then runs validation if the parameter is `@Valid`. Since Spring Framework 6.1, it can also bind through a constructor, so records work as `@ModelAttribute` targets.

Binding by parameter name has the same mass-assignment risk as binding JSON onto an entity: any request parameter that matches a property is set. The best defence is again a dedicated type with only the bindable fields. When that is not possible, restrict the binder in the controller:

```java title="BinderRestrictions.java"
@InitBinder("profileForm")
void restrictFields(WebDataBinder binder) {
    binder.setAllowedFields("displayName", "bio");   // everything else is ignored
}
```

`@InitBinder` methods run before binding for the named model attribute, and can also register a per-controller editor or formatter. An allow-list is safer than `setDisallowedFields`, because a newly added sensitive field is excluded by default.

### Putting the pipeline together

For a single request, the order is: the handler method is selected, each argument is resolved (Jackson for `@RequestBody`, `DataBinder` and the conversion service for parameters and model attributes), conversion failures become 400s immediately, validation then runs on successfully bound arguments, and only then does the method body execute. Knowing the order tells you which layer to inspect when a value arrives wrong: a wrong *type* or *format* is a conversion problem; a wrong *value* that converted fine is a validation problem.

## In real systems

Production APIs layer their checks. Input DTOs carry structural constraints; controllers validate with `@Valid`; one `@RestControllerAdvice` turns `MethodArgumentNotValidException`, `HandlerMethodValidationException`, `HttpMessageNotReadableException` and `MethodArgumentTypeMismatchException` into the same error format. Services enforce business rules (uniqueness, state transitions, limits that depend on the account) and throw domain exceptions mapped to `409` or `422`. The database keeps `NOT NULL`, length, foreign-key and unique constraints as the last line of defence, because data also arrives through migrations, scripts and other services.

Sizes deserve special care: `@Size(max = ...)` on strings should match the column length, and request and upload size limits belong at the server and gateway too, since a 2 GB JSON body is parsed before any annotation sees it. Teams also write `@WebMvcTest` slice tests ([[c6-webmvctest]]) that post invalid bodies and assert on the exact error JSON, which keeps the error contract stable for clients.

## Trade-offs and alternatives

Declarative validation is concise, standard, reusable and self-documenting (springdoc reads the annotations into the OpenAPI schema). Its limits are expressiveness and context: annotations struggle with conditional rules ("required if country is US"), and they cannot know about the database or the current user. Custom constraints extend the reach, but a constraint that needs half the domain model is usually a service rule wearing an annotation.

Alternatives include hand-written checks in the service (flexible, but scattered and inconsistent), JSON Schema validation at an API gateway (language-neutral, but far from the code and blind to types), and validating inside the DTO's compact constructor (always enforced, but it fails during deserialization with a single generic error rather than a list of field errors). Most teams combine annotation validation at the edge with explicit business checks in services.

## Common mistakes

- **Missing `spring-boot-starter-validation`.** Annotations compile but nothing is enforced. Add the starter.
- **Forgetting `@Valid` on the `@RequestBody` parameter.** The DTO's constraints are ignored. Add it, and add a test that posts invalid input.
- **Forgetting `@Valid` on nested objects and list elements.** Inner constraints are skipped. Use `@Valid Address` and `List<@Valid OrderLine>`.
- **Using `@Size` or `@Email` alone for required fields.** They accept `null`. Pair them with `@NotNull` or `@NotBlank`.
- **Groups that skip the Default group.** `@Validated(OnCreate.class)` ignores ungrouped constraints. Make groups extend `Default`.
- **Expecting validation on self-invocation or on objects created with `new`.** Method validation needs a call through the Spring proxy.
- **Putting business rules in annotations.** Uniqueness and balance checks need the database and transactions; do them in the service and back them with database constraints.
- **Returning `500` for client errors.** Unhandled `ConstraintViolationException` becomes 500; map it, and binding failures, to 400 in one advice.

## Interview perspective

**"How do you validate a request body in Spring Boot?"** Add the validation starter, annotate DTO fields with constraints, put `@Valid` on the `@RequestBody` parameter, and handle `MethodArgumentNotValidException` centrally to return 400 with field errors. Mention cascading with nested `@Valid`.

**"`@Valid` versus `@Validated`?"** `@Valid` is the Jakarta standard: triggers validation and cascades. `@Validated` is Spring's: supports groups and enables proxy-based method validation on beans. A strong answer adds that since Spring 6.1, constraints on controller parameters work without `@Validated`.

**"How would you validate that end date is after start date?"** A class-level custom constraint whose validator sees the whole object and attaches the violation to the `end` property with `ConstraintValidatorContext`.

**"Where does a uniqueness check go?"** In the service, backed by a unique index, because annotation validation cannot see other transactions; a validator that queries the database still races with concurrent inserts.

**"Why might a service-level constraint return 500?"** Method validation throws `ConstraintViolationException`, which Spring MVC does not map to 400 by default.

## Practice

1. Write a `CreateEventRequest` with a required title (2 to 80 characters), a required future start time, an optional end time after the start, and 1 to 5 non-blank tags. Decide which rules need a custom constraint.
2. Implement `@ValidDateRange` generically using a `HasDateRange` interface, and apply it to two different DTOs.
3. Reproduce the Default-group trap with a test, then fix it by making the group extend `Default`.
4. Write a `@RestControllerAdvice` that returns the same error shape for an invalid body, a malformed JSON body and a non-numeric `?page=abc`.

```quiz
Q: A DTO field is declared `@Size(min = 2, max = 50) String displayName`. The client omits `displayName` from the JSON. What happens with `@Valid` on the request body?
- [ ] Validation fails with "size must be between 2 and 50"
- [x] Validation passes, and `displayName` is `null`
- [ ] Jackson rejects the request because a field is missing
- [ ] Validation fails with "must not be null"
> Almost every Bean Validation constraint treats `null` as valid, so presence and format stay separate concerns. To make the field required, add `@NotBlank` (or `@NotNull`). Jackson does not reject missing properties; it passes `null` for a missing record component.
```

```quiz
Q: A controller uses `@Validated(OnCreate.class) @RequestBody ProductRequest r`. `ProductRequest` has `@NotBlank String name` with no groups. A request with an empty name arrives. What happens, assuming `OnCreate` is a plain empty interface?
- [ ] 400, because `@NotBlank` always runs
- [x] The request is accepted, because only constraints in `OnCreate` are checked
- [ ] Startup fails because `name` has no group
- [ ] 500, because groups cannot be used on request bodies
> Ungrouped constraints belong to `Default`, and requesting `OnCreate` validates only that group. Declaring `interface OnCreate extends Default {}` or requesting both groups fixes it. The bug fails open, which is why it often reaches production.
```

```quiz
Q: In `@Service @Validated class OrderService`, method `place()` calls `this.reserve("", 0)`, where `reserve` has `@NotBlank` and `@Positive` parameters. What happens?
- [ ] `ConstraintViolationException` is thrown before `reserve` runs
- [x] `reserve` runs with the invalid arguments, because the call bypasses the proxy
- [ ] The application fails to start
- [ ] Spring returns 400 to the client
> Method validation is applied by an AOP proxy around the bean. A call on `this` goes directly to the target object, so no interception happens, the same reason self-invoked `@Transactional` methods get no transaction.
```

## Quick revision {#quick-revision}

- Two stages: **binding/conversion** (text to typed values; failures are 400s before validation) then **constraint validation**.
- **Jakarta Bean Validation** = the spec (`jakarta.validation`); **Hibernate Validator** = the implementation; needs `spring-boot-starter-validation`.
- Violations are collected, not fail-fast; nested objects need `@Valid` (cascade), list elements need `List<@Valid T>`.
- **`@Valid`**: standard, triggers validation, cascades, no groups. **`@Validated`**: Spring, groups, and on a class enables method validation via a proxy.
- `@RequestBody` failure: `MethodArgumentNotValidException` (400). Controller parameter constraints (Spring 6.1+): `HandlerMethodValidationException` (400). Service method validation: `ConstraintViolationException` (500 unless handled).
- **Null is valid** for almost all constraints; `@NotNull` < `@NotEmpty` < `@NotBlank`. `@Min`/`@Max` not for floating point; `@Pattern` matches the whole string; `@Email` is permissive.
- **Custom constraint** = annotation with `message`, `groups`, `payload` + `ConstraintValidator`; return `true` for `null`; cross-field = class-level constraint with `addPropertyNode`.
- **Groups**: ungrouped constraints are in `Default`; requesting a group skips `Default` unless the group extends it. `@GroupSequence` orders and short-circuits.
- **Method validation**: `@Validated` bean + parameter/return constraints; no self-invocation, private or final methods; overriding methods must not strengthen parameter constraints.
- **`BindingResult`** must directly follow the validated parameter; `FieldError` has field, rejected value, message, codes.
- **Converter** (one-way), **Formatter** (two-way, locale-aware), **DataBinder** (applies params to objects; restrict with `setAllowedFields`). They do not affect `@RequestBody` JSON, which Jackson converts.

## Key takeaways {#key-takeaways}

- Validate structure at the edge with annotations on request DTOs, and enforce business rules in services backed by database constraints.
- `@Valid` triggers and cascades; `@Validated` adds groups and method validation, and only works through Spring proxies.
- Pair format constraints with presence constraints, because `null` passes almost every rule.
- Groups fail open when they skip the Default group; separate DTOs often avoid groups entirely.
- Binding failures and validation failures are different exceptions, and a consistent API must handle both in one place.
- Know which converter is in play: Jackson for JSON bodies, the conversion service and DataBinder for everything else.
