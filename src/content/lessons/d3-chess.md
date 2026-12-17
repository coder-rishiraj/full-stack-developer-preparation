---
summary: Chess is the low-level design problem where behaviour, not only data, differs between objects, and where one rule (never leave your own king in check) cuts across every piece. You will design and build a complete, rule-correct chess engine core in Java, prove it correct with perft counts, and handle undo, draws and two players moving at once in an online game.
difficulty: advanced
minutes: 75
objectives:
  - Clarify the scope of a chess design and split the rules into piece geometry, position-wide rules and game bookkeeping
  - Compare piece subclasses, movement-rule objects and a single rules switch, and justify the choice for a given requirement
  - Implement legal move generation in Java by generating geometric moves and filtering out any that leave the king attacked
  - Implement castling, en passant, promotion, checkmate, stalemate and draw claims, and trace the state each move changes
  - Test a move generator with perft counts and explain why a single wrong rule changes the numbers
  - Design an online game session that accepts exactly one move per turn when two requests race
---

## Introduction

"Design a chess game." Like every low-level design (LLD) prompt, it is one sentence with no specification. Unlike the parking lot or the library, you already know the full specification: the rules of chess, which have been stable for well over a century and are written down precisely by FIDE, the international chess federation. The difficulty is not discovering the rules. It is organising them so that a 32-piece, 64-square game with half a dozen special cases does not collapse into one 600-line method.

Chess is a favourite senior LLD question for three reasons. First, the pieces genuinely **behave** differently: a knight jumps, a bishop slides, a pawn moves one way and captures another. That is the situation where polymorphism earns its keep, in contrast with the parking lot, where vehicle types differ only in data (see [[d3-parking-lot]]). Second, one rule cuts across every piece: a move is illegal if it leaves your own king attacked. A design that puts all knowledge inside the pieces cannot express that rule, so you must decide what lives in a piece and what lives in the game. Third, some rules depend on **history** rather than on the current board: castling needs to know whether the king has moved, en passant needs to know what the last move was, and draws by repetition need every earlier position. History has to live somewhere.

This lesson builds a complete, rule-correct chess core. By the end you will have code that plays every legal move (including castling, en passant and promotion), detects check, checkmate and stalemate, supports undo, reports draw claims, and passes the standard **perft** tests that chess programmers use to prove a move generator correct. It closes with an online version where two players' requests can race, and with the questions interviewers ask about it.

## Before you start

- **The LLD method** — clarify, find entities, assign responsibilities, walk the flows, code, extend. It is taught in [[d3-parking-lot]]; this lesson uses it without re-explaining each step.
- **Interfaces and polymorphism** — the move rules are called through an interface. See [[c1-interfaces]] and [[c1-polymorphism]].
- **Records, enums and sealed interfaces** — moves and pieces are records; piece types are an enum; the movement rules form a sealed interface. See [[c1-records]], [[c1-enums]] and [[c1-sealed]].
- **Strategy and Command** — each kind of movement is a strategy object, and each move carries what is needed to undo it. See [[d2-strategy]] and [[d2-command]].
- **Composition over inheritance** — the central design choice here. See [[d1-composition-vs-inheritance]].
- **Recursion and backtracking** — the perft test and any chess AI walk a tree of moves by doing a move, recursing and undoing it. See [[a1-recursion]] and [[a9-constraint-backtracking]].
- **The rules of chess** — you need to know how each piece moves. The special rules (castling, en passant, promotion, draws) are explained here.

## The intuition

Think about how a tournament arbiter checks a move. They do not consult a rule for "white knight on g1 to f3 in the opening". They ask three questions in order. Can that piece move that way at all? (A knight moves in an L, so yes.) Do the circumstances allow it? (The destination is empty or holds an enemy piece.) Does the move leave the mover's own king attacked? If all three pass, the move stands.

Those three questions map onto three layers of code:

1. **Piece geometry** — the shape of a piece's movement on an otherwise empty board, plus how blocking pieces stop it. This differs per piece and is the natural home for polymorphism.
2. **Position-wide rules** — rules that need the whole position: king safety, castling, en passant, checkmate and stalemate. No single piece can answer these.
3. **Game bookkeeping** — whose turn it is, the move history for undo, how often each position has occurred, and whether the game is over.

The analogy stops working in one place. An arbiter judges a single proposed move. A program usually needs *all* legal moves, because "checkmate" means "in check and no legal move exists", and a user interface wants to highlight every square a piece may go to. So the core operation of the design is "list the legal moves in this position", and checking a single move becomes "is it in that list?".

```mermaid title="Three layers decide whether a move is legal"
flowchart LR
    I["Input: e2e4"] --> G["Piece geometry: can a pawn go e2 to e4?"]
    G --> P["Position rules: path clear? castling or en passant allowed?"]
    P --> K["King safety: is our king attacked after the move?"]
    K --> A["Apply, record history, check for game end"]
```

Read the diagram left to right: each stage only sees moves that survived the stage before it, and only the last stage needs to look at the board after the move has been made.

## Step 1: Clarify the requirements

Chess has a fixed rulebook, so clarifying is mostly about **scope**: which parts of a chess product you are building.

| Question | Assumed answer for this lesson | Why it matters to the design |
|---|---|---|
| Full rules or a simplified subset? | Full rules: castling, en passant, promotion to any piece | Special rules need history in the position |
| Human against human, or against a computer? | Two humans; a computer player is an extension | A `Player` abstraction can come later |
| Local (one device) or online? | Local core first, then an online session | Online play adds concurrency and persistence |
| How are moves entered? | Coordinate notation such as `e2e4` and `e7e8q` | Parsing stays trivial; human notation (`Nf3`) is an extension |
| Which endings must be detected? | Checkmate, stalemate, draw claims by threefold repetition and the fifty-move rule | Repetition requires remembering positions |
| Undo? | Yes, any number of moves | Each move must record what it changed |
| Clocks, ratings, spectators, saved games? | Out of scope; discuss as extensions | Keeps the core small |

The **functional requirements** are the operations: start a game (from the standard position or a given one), make a move, list legal moves, report status, undo. The **non-functional requirements** are correctness (chess players notice an illegal move immediately), testability (rules are subtle, so they must be checkable automatically), and extensibility (variants, clocks and AI players are the obvious next requests). These shape the design as much as the rules do: correctness and testability are why this lesson ends with perft tests, and extensibility is why piece movement sits behind an interface.

> [!TIP] Say the scope out loud
> In an interview, propose: "Standard moves and check detection first, then castling, en passant and promotion if time allows; AI and clocks are extensions." Interviewers want to see the special rules handled, but they want working core flow first. Scoping out loud (see [[a14-clarifying-requirements]]) prevents a half-finished castling method at minute 40.

## Step 2: Entities and relationships

Underline the nouns in the requirements: *game*, *board*, *square*, *piece*, *move*, *player*, *turn*, *history*, *position*. Not every noun becomes a class.

- **Piece** — a colour and a type. It has no position of its own in this design: where a piece stands is the board's business, so moving a piece never has to update two objects.
- **PieceType** — king, queen, rook, bishop, knight, pawn. Each type maps to a **movement rule**.
- **MovementRule** — the geometry of one kind of movement. Three implementations cover all six pieces: sliders (bishop, rook, queen), leapers (knight, king) and the pawn.
- **Board** — 64 squares, each empty or holding a piece. It answers "what is on this square?" and nothing more.
- **Move** — from-square, to-square, a kind (normal, double pawn push, en passant, castling) and an optional promotion piece. A move is a value: two moves with the same fields are equal.
- **Position** — the board *plus* the remembered history that affects legality: side to move, castling rights, the en passant square and the move counters. It can make and unmake a move.
- **Rules** — legal-move generation, attack detection, castling, checkmate and stalemate: everything that needs the whole position.
- **Game** — the facade players use: validates input, keeps the undo history and the repetition counts, and reports status.

*Square* is not a class here: an `int` from 0 to 63 is enough, and the conversion helpers (`file`, `rank`, `name`) live beside it. *Player* is not a class yet either; until there is an AI or a network client, a player is whoever calls `play`.

### Should each piece be a subclass?

The classic answer is `abstract class Piece` with six subclasses, each overriding `getMoves`. In the parking lot, this lesson's companion argued *against* a vehicle hierarchy because vehicles only differed in data. Pieces are different: they differ in behaviour, so polymorphism is justified. The real question is *where* the polymorphism goes.

Look at the six pieces closely and the behaviour collapses into three shapes. A bishop, a rook and a queen all slide along directions until blocked; they differ only in *which* directions. A knight and a king both jump once to a fixed set of offsets. Only the pawn is unique. So there are three behaviours, not six, and the queen is exactly a rook plus a bishop. Six subclasses would repeat the sliding loop three times and the jumping loop twice.

This design therefore puts polymorphism in a small **movement-rule** hierarchy (a [[d2-strategy]]) and composes each piece type with the rule it uses. A piece type does not *inherit* how it moves; it *has* a rule.

| Design | How a piece's moves are found | Strengths | Weaknesses | Choose this when |
|---|---|---|---|---|
| Subclass per piece (`Knight extends Piece`) | Overridden `getMoves` in each subclass | Familiar; each piece's code in one place | Sliding and jumping loops duplicated; pieces tempted to hold their own square | The interviewer expects it, or pieces will gain very different behaviour (abilities in a fantasy variant) |
| Movement-rule objects (this lesson) | Piece type maps to a `Slider`, `Leaper` or `PawnRule` | No duplication; a new piece is often a new combination of directions | One more level of indirection to explain | Variants with new pieces built from existing movements are likely |
| One rules class with a `switch` on type | A method per piece type in a single class | Fastest to write; easy to follow for six types | Grows into a god class; every variant edits it | A throwaway prototype, or a performance-tuned engine that inlines everything |

None of the three is wrong in an interview, provided you can say why you chose it. What *is* wrong is putting king safety inside the pieces, because no single piece can see the whole board after the move.

> [!NOTE] A real variant shows the payoff
> Some chess variants add pieces such as the *archbishop* (bishop plus knight) or the *chancellor* (rook plus knight). With movement rules, each is a list of rules to combine; with subclasses, each is a new class that copies two existing loops.

## Step 3: Assign responsibilities

The rule from the parking lot still holds: **put each operation in the class that has the information it needs.**

| Operation | Owner | Reason |
|---|---|---|
| "Where can a bishop on c1 go if nothing else mattered?" | `Slider` (the bishop's rule) | Only the movement shape and the blocking pieces are needed |
| "Does the piece on f7 attack e8?" | The piece's `MovementRule` | Same geometry; pawns need a separate answer because they capture diagonally but move straight |
| "Is castling allowed?" | `Rules` | Needs castling rights (history), empty squares and attacks by the opponent |
| "Is this move legal?" | `Rules` | Needs to try the move and check the king, which no piece can do |
| "Apply and take back a move" | `Position` | It owns the board, rights, en passant square and counters that a move changes |
| "Whose turn, what happened before, is it over?" | `Game` | It owns the history stack and the repetition counts |

The split between `Position` and `Game` is deliberate. `Position` is everything that determines which moves are legal right now, which is exactly what a chess engine needs to search millions of times a second. `Game` holds things that matter to people: the list of moves played, how often a position has occurred, and the decision that a game is over. An AI player can explore on a copy of the `Position` without touching the `Game`.

```mermaid title="Chess classes and their relationships"
classDiagram
  class Game {
    -history: Deque~Undo~
    -seen: Map~String, Integer~
    +play(String uci)
    +undo()
    +status() Status
    +drawClaim() Optional
  }
  class Position {
    +board: Board
    +toMove: Color
    +castling: int
    +enPassant: int
    +make(Move) Undo
    +unmake(Undo)
  }
  class Board {
    -squares: array of 64 Piece
    +at(int) Piece
    +kingOf(Color) int
  }
  class Rules {
    +legalMoves(Position) List
    +isAttacked(Board, int, Color) boolean
    +inCheck(Position) boolean
  }
  class MovementRule {
    <<interface>>
    +addMoves(Position, int, List)
    +attacks(Board, int, int, Color) boolean
  }
  class Slider
  class Leaper
  class PawnRule
  class Piece {
    <<record>>
    +color: Color
    +type: PieceType
  }
  class Move {
    <<record>>
    +from: int
    +to: int
    +kind: MoveKind
  }
  Game *-- Position
  Position *-- Board
  Board o-- Piece
  Game ..> Rules : asks
  Rules ..> MovementRule : delegates geometry
  MovementRule <|.. Slider
  MovementRule <|.. Leaper
  MovementRule <|.. PawnRule
  Position ..> Move : makes
```

The things to notice: the pieces point at nothing (they do not know their square), the geometry hierarchy has three members rather than six, and `Rules` is the only class that combines geometry with the position. The filled diamonds are composition: a position cannot exist without its board, and a game owns its position.

## Step 4: Walk through a move

Trace what happens when a player calls `play("e2e4")`, before writing the code that does it.

1. `Game` checks the game is not already over.
2. `Game` asks `Rules` for the legal moves in the current position.
3. `Rules` asks each of the mover's pieces for its geometric moves, adds castling moves if allowed, and then **tries each move**: it makes the move on the position, asks whether the mover's king is now attacked, and unmakes it. Survivors are legal.
4. `Game` looks for a legal move whose text is `e2e4`. If there is none, it works out a helpful reason (no piece there, wrong colour, the piece cannot move that way, or the move would expose the king).
5. `Game` makes the move for real, pushes the returned undo record onto its history, and counts the new position for the repetition rule.

```mermaid title="The life of one move"
sequenceDiagram
    participant P as Player
    participant G as Game
    participant R as Rules
    participant M as MovementRule
    participant S as Position
    P->>G: play("e2e4")
    G->>R: legalMoves(position)
    R->>M: addMoves(position, square, list)
    M-->>R: geometric moves
    loop each candidate
        R->>S: make(move)
        R->>R: isAttacked(own king)?
        R->>S: unmake(undo)
    end
    R-->>G: legal moves
    G->>S: make(e2e4)
    S-->>G: Undo record
    G->>G: push Undo, count position
```

Tracing reveals two decisions the class diagram hides. First, legality is checked by **trying the move** rather than by reasoning about pins in advance; this is simpler and handles every awkward case (pins, discovered checks, the en passant capture that opens a line to the king) with one rule. Second, `make` must return everything needed to reverse it, because the same position object is reused for every trial. That record is a small application of the [[d2-command]] pattern: a move plus the state needed to undo it.

## The implementation

The complete program is one file, `ChessDemo.java`, compiled and run on Java 21. It is shown in seven parts; together they form the body of `public class ChessDemo`, which imports `java.util.*` and `java.util.concurrent.*`. Squares are numbered 0 to 63, with a1 = 0, h1 = 7 and h8 = 63, so `rank * 8 + file` gives a square and `square % 8` and `square / 8` take it apart.

### Value types and the board

```java title="ChessDemo.java (part 1: value types and the board)"
enum Color {
    WHITE, BLACK;
    Color opponent() { return this == WHITE ? BLACK : WHITE; }
    int forward() { return this == WHITE ? 1 : -1; }   // pawn direction
}

enum PieceType {
    PAWN('p'), KNIGHT('n'), BISHOP('b'), ROOK('r'), QUEEN('q'), KING('k');

    final char symbol;
    PieceType(char symbol) { this.symbol = symbol; }

    MovementRule rule() {
        return switch (this) {
            case PAWN -> Movement.PAWN;
            case KNIGHT -> Movement.KNIGHT;
            case BISHOP -> Movement.BISHOP;
            case ROOK -> Movement.ROOK;
            case QUEEN -> Movement.QUEEN;
            case KING -> Movement.KING;
        };
    }
}

record Piece(Color color, PieceType type) {
    char symbol() {   // FEN style: white upper case, black lower case
        return color == Color.WHITE ? Character.toUpperCase(type.symbol) : type.symbol;
    }
    static Piece fromSymbol(char c) {
        Color color = Character.isUpperCase(c) ? Color.WHITE : Color.BLACK;
        for (PieceType t : PieceType.values())
            if (t.symbol == Character.toLowerCase(c)) return new Piece(color, t);
        throw new IllegalArgumentException("bad piece " + c);
    }
}

// Squares are 0..63: a1 = 0, h1 = 7, a8 = 56, h8 = 63.
static int sq(int file, int rank) { return rank * 8 + file; }
static int file(int square) { return square % 8; }
static int rank(int square) { return square / 8; }
static boolean onBoard(int file, int rank) {
    return file >= 0 && file < 8 && rank >= 0 && rank < 8;
}
static String name(int square) {
    return "" + (char) ('a' + file(square)) + (rank(square) + 1);
}
static int parse(String name) { return sq(name.charAt(0) - 'a', name.charAt(1) - '1'); }

enum MoveKind { NORMAL, DOUBLE_PUSH, EN_PASSANT, CASTLE }

record Move(int from, int to, MoveKind kind, PieceType promotion) {
    static Move of(int from, int to) {
        return new Move(from, to, MoveKind.NORMAL, null);
    }
    String uci() {   // coordinate notation: e2e4, e7e8q
        String suffix = promotion == null ? "" : String.valueOf(promotion.symbol);
        return name(from) + name(to) + suffix;
    }
}

static final class Board {
    private final Piece[] squares = new Piece[64];

    Piece at(int square) { return squares[square]; }
    void put(int square, Piece piece) { squares[square] = piece; }
    Piece remove(int square) {
        Piece p = squares[square];
        squares[square] = null;
        return p;
    }

    int kingOf(Color color) {
        for (int s = 0; s < 64; s++)
            if (squares[s] != null && squares[s].color() == color
                    && squares[s].type() == PieceType.KING) return s;
        throw new IllegalStateException("no " + color + " king");
    }

    String render() {
        StringBuilder sb = new StringBuilder();
        for (int r = 7; r >= 0; r--) {
            sb.append(r + 1).append(' ');
            for (int f = 0; f < 8; f++) {
                Piece p = squares[sq(f, r)];
                sb.append(p == null ? '.' : p.symbol()).append(f < 7 ? " " : "\n");
            }
        }
        return sb.append("  a b c d e f g h").toString();
    }
}
```

`Color.forward()` is the one place that knows white pawns move up the board and black pawns move down; every pawn rule uses it instead of an `if` on colour. `Piece` is a record with no square, which keeps one source of truth for where pieces are: the board's array. `Move` is a record too, so two `Move` objects with the same fields are equal, and `uci()` produces the coordinate notation used by the Universal Chess Interface (UCI) protocol that engines speak, such as `e2e4` or `e7e8q`. `MoveKind` marks the moves whose side effects go beyond "lift a piece, put it down": a double pawn push creates an en passant chance, en passant removes a pawn from a different square, and castling moves a rook too.

### Movement rules

```java title="ChessDemo.java (part 2: movement rules)"
/** The geometry of one kind of piece. Knows nothing about check, turns or history. */
sealed interface MovementRule permits Slider, Leaper, PawnRule {
    void addMoves(Position pos, int from, List<Move> out);
    boolean attacks(Board board, int from, int target, Color color);
}

/** Bishop, rook, queen: move any distance along a direction until blocked. */
record Slider(int[][] directions) implements MovementRule {
    public void addMoves(Position pos, int from, List<Move> out) {
        Color me = pos.board.at(from).color();
        for (int[] d : directions) {
            for (int f = file(from) + d[0], r = rank(from) + d[1]; onBoard(f, r);
                    f += d[0], r += d[1]) {
                Piece there = pos.board.at(sq(f, r));
                if (there == null) { out.add(Move.of(from, sq(f, r))); continue; }
                if (there.color() != me) out.add(Move.of(from, sq(f, r)));   // capture
                break;                                                        // blocked
            }
        }
    }
    public boolean attacks(Board board, int from, int target, Color color) {
        for (int[] d : directions) {
            for (int f = file(from) + d[0], r = rank(from) + d[1]; onBoard(f, r);
                    f += d[0], r += d[1]) {
                if (sq(f, r) == target) return true;
                if (board.at(sq(f, r)) != null) break;
            }
        }
        return false;
    }
}

/** Knight and king: one jump to each listed offset. */
record Leaper(int[][] offsets) implements MovementRule {
    public void addMoves(Position pos, int from, List<Move> out) {
        Color me = pos.board.at(from).color();
        for (int[] o : offsets) {
            int f = file(from) + o[0], r = rank(from) + o[1];
            if (!onBoard(f, r)) continue;
            Piece there = pos.board.at(sq(f, r));
            if (there == null || there.color() != me) out.add(Move.of(from, sq(f, r)));
        }
    }
    public boolean attacks(Board board, int from, int target, Color color) {
        for (int[] o : offsets) {
            int f = file(from) + o[0], r = rank(from) + o[1];
            if (onBoard(f, r) && sq(f, r) == target) return true;
        }
        return false;
    }
}

/** Pawns move one way and capture another, so they get their own rule. */
record PawnRule() implements MovementRule {
    public void addMoves(Position pos, int from, List<Move> out) {
        Color me = pos.board.at(from).color();
        int f = file(from), r = rank(from), dir = me.forward();
        int startRank = me == Color.WHITE ? 1 : 6;
        int one = sq(f, r + dir);
        if (pos.board.at(one) == null) {
            addWithPromotion(from, one, out);
            int two = sq(f, r + 2 * dir);
            if (r == startRank && pos.board.at(two) == null)
                out.add(new Move(from, two, MoveKind.DOUBLE_PUSH, null));
        }
        for (int df : new int[] {-1, 1}) {
            if (!onBoard(f + df, r + dir)) continue;
            int target = sq(f + df, r + dir);
            Piece there = pos.board.at(target);
            if (there != null && there.color() != me)
                addWithPromotion(from, target, out);
            else if (target == pos.enPassant)
                out.add(new Move(from, target, MoveKind.EN_PASSANT, null));
        }
    }
    private static void addWithPromotion(int from, int to, List<Move> out) {
        if (rank(to) == 0 || rank(to) == 7) {
            for (PieceType t : List.of(PieceType.QUEEN, PieceType.ROOK,
                    PieceType.BISHOP, PieceType.KNIGHT))
                out.add(new Move(from, to, MoveKind.NORMAL, t));
        } else {
            out.add(Move.of(from, to));
        }
    }
    public boolean attacks(Board board, int from, int target, Color color) {
        int r = rank(from) + color.forward();
        return rank(target) == r && Math.abs(file(target) - file(from)) == 1;
    }
}

static final class Movement {
    static final int[][] STRAIGHT = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    static final int[][] DIAGONAL = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    static final int[][] ALL = {{1, 0}, {-1, 0}, {0, 1}, {0, -1},
                                {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    static final int[][] KNIGHT_JUMPS = {{1, 2}, {2, 1}, {2, -1}, {1, -2},
                                         {-1, -2}, {-2, -1}, {-2, 1}, {-1, 2}};
    static final MovementRule PAWN = new PawnRule();
    static final MovementRule KNIGHT = new Leaper(KNIGHT_JUMPS);
    static final MovementRule BISHOP = new Slider(DIAGONAL);
    static final MovementRule ROOK = new Slider(STRAIGHT);
    static final MovementRule QUEEN = new Slider(ALL);   // rook plus bishop
    static final MovementRule KING = new Leaper(ALL);    // castling is added by Rules
}
```

The **sealed interface** lists its three implementations, so the compiler knows there are no others; a `switch` over a `MovementRule` could be exhaustive without a default. Each rule answers two questions. `addMoves` lists geometric moves: squares the piece could reach, stopping at the first blocker and including it only when it is an enemy piece. `attacks` asks whether the piece covers one target square, which is what check detection needs.

Why two methods, when "attacks" looks like "has a move to"? Because of the pawn. A pawn *moves* straight ahead but *attacks* diagonally, and it attacks a diagonal square even when that square is empty (which is why a king cannot step there). A pawn on e4 can move to e5 but attacks d5 and f5. If check detection reused move generation, a king could walk in front of a pawn's diagonal and the program would call it safe. For sliders and leapers, the two answers coincide, which is why their `attacks` reads like a pared-down `addMoves`.

`Slider` and `Leaper` take their direction tables as data, so `Movement` builds all six pieces from three classes: the queen is `new Slider(ALL)`, which is the rook's four directions plus the bishop's four. The king is a one-step leaper in all eight directions; castling is not here, because it depends on history and attacks that only `Rules` can see. Promotion lives in `PawnRule.addWithPromotion`: a pawn reaching the last rank produces four moves, one per piece it may become, which is how underpromotion to a knight becomes possible.

### The position: make and unmake

```java title="ChessDemo.java (part 3: the position with make and unmake)"
static final int WHITE_KINGSIDE = 1, WHITE_QUEENSIDE = 2;
static final int BLACK_KINGSIDE = 4, BLACK_QUEENSIDE = 8;

/** Everything that decides which moves are legal: pieces plus remembered history. */
static final class Position {
    final Board board = new Board();
    Color toMove = Color.WHITE;
    int castling;            // bit set of the four castling rights above
    int enPassant = -1;      // square a pawn may capture onto this turn, or -1
    int halfmoveClock;       // plies since the last capture or pawn move
    int fullmove = 1;

    /** What make() changed, so unmake() can restore it exactly. */
    record Undo(Move move, Piece moved, Piece captured, int capturedOn,
                int castling, int enPassant, int halfmoveClock) {}

    Undo make(Move m) {
        Piece moving = board.at(m.from());
        int capturedOn = m.kind() == MoveKind.EN_PASSANT
                ? sq(file(m.to()), rank(m.from()))   // the pawn beside us
                : m.to();
        Undo undo = new Undo(m, moving, board.remove(capturedOn), capturedOn,
                castling, enPassant, halfmoveClock);
        board.remove(m.from());
        board.put(m.to(), m.promotion() == null
                ? moving : new Piece(moving.color(), m.promotion()));
        if (m.kind() == MoveKind.CASTLE) moveCastlingRook(m, false);
        enPassant = m.kind() == MoveKind.DOUBLE_PUSH ? (m.from() + m.to()) / 2 : -1;
        castling &= ~(rightsLostAt(m.from()) | rightsLostAt(m.to()));
        boolean reset = moving.type() == PieceType.PAWN || undo.captured() != null;
        halfmoveClock = reset ? 0 : halfmoveClock + 1;
        if (toMove == Color.BLACK) fullmove++;
        toMove = toMove.opponent();
        return undo;
    }

    void unmake(Undo u) {
        toMove = toMove.opponent();
        if (toMove == Color.BLACK) fullmove--;
        Move m = u.move();
        board.remove(m.to());
        board.put(m.from(), u.moved());   // also undoes a promotion
        if (u.captured() != null) board.put(u.capturedOn(), u.captured());
        if (m.kind() == MoveKind.CASTLE) moveCastlingRook(m, true);
        castling = u.castling();
        enPassant = u.enPassant();
        halfmoveClock = u.halfmoveClock();
    }

    private void moveCastlingRook(Move m, boolean back) {
        int rank = rank(m.from());
        boolean kingside = file(m.to()) == 6;
        int corner = sq(kingside ? 7 : 0, rank), beside = sq(kingside ? 5 : 3, rank);
        if (back) board.put(corner, board.remove(beside));
        else board.put(beside, board.remove(corner));
    }

    /** Moving from, or capturing on, a king or rook home square ends those rights. */
    private static int rightsLostAt(int square) {
        return switch (square) {
            case 4 -> WHITE_KINGSIDE | WHITE_QUEENSIDE;    // e1
            case 7 -> WHITE_KINGSIDE;                      // h1
            case 0 -> WHITE_QUEENSIDE;                     // a1
            case 60 -> BLACK_KINGSIDE | BLACK_QUEENSIDE;   // e8
            case 63 -> BLACK_KINGSIDE;                     // h8
            case 56 -> BLACK_QUEENSIDE;                    // a8
            default -> 0;
        };
    }

    /** Identity for the repetition rule: placement, side, rights, live en passant. */
    String key() {
        StringBuilder sb = new StringBuilder();
        for (int s = 0; s < 64; s++)
            sb.append(board.at(s) == null ? '.' : board.at(s).symbol());
        sb.append(toMove == Color.WHITE ? 'w' : 'b').append(castling);
        if (enPassant >= 0 && Rules.enPassantPossible(this)) sb.append(name(enPassant));
        return sb.toString();
    }

    static Position fromFen(String fen) {
        String[] f = fen.split(" ");
        Position p = new Position();
        int rank = 7, file = 0;
        for (char c : f[0].toCharArray()) {
            if (c == '/') { rank--; file = 0; }
            else if (Character.isDigit(c)) file += c - '0';
            else p.board.put(sq(file++, rank), Piece.fromSymbol(c));
        }
        p.toMove = f[1].equals("w") ? Color.WHITE : Color.BLACK;
        for (char c : f[2].toCharArray()) {
            p.castling |= switch (c) {
                case 'K' -> WHITE_KINGSIDE; case 'Q' -> WHITE_QUEENSIDE;
                case 'k' -> BLACK_KINGSIDE; case 'q' -> BLACK_QUEENSIDE;
                default -> 0;
            };
        }
        p.enPassant = f[3].equals("-") ? -1 : parse(f[3]);
        if (f.length > 4) {
            p.halfmoveClock = Integer.parseInt(f[4]);
            p.fullmove = Integer.parseInt(f[5]);
        }
        return p;
    }
}
```

`Position` holds the board and the four pieces of history that change which moves are legal. These are the same fields as Forsyth–Edwards Notation (FEN), the standard one-line text format for a chess position, which is why `fromFen` can set up any test position in one call. In the starting FEN `rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1`, the six fields are the pieces rank by rank from rank 8 (digits count empty squares), the side to move, the castling rights still available, the en passant square (`-` for none), the half-move clock and the full-move number.

`make` is the most delicate method in the program, so walk through it:

- It records the moving piece and the captured piece *before* changing anything. For en passant, the captured pawn is not on the destination square but beside the moving pawn: same file as the destination, same rank as the start.
- It moves the piece, replacing it with the promotion piece if there is one. Castling also moves the rook from the corner to the square the king passed over.
- It sets the new en passant square: after a double push, the square the pawn skipped (the average of from and to); after any other move, none. An en passant chance lasts exactly one move.
- It clears castling rights with a bit mask. Moving *from* e1 removes both white rights; moving from h1, or *capturing on* h1, removes white's kingside right. Checking the `to` square catches the easy-to-miss case of a rook being captured before it ever moves.
- It resets the half-move clock on a pawn move or capture and increments it otherwise, increments the full-move number after black moves, and switches the side to move.

`unmake` reverses those steps using the `Undo` record. It does not recompute castling rights or the en passant square; it restores the saved values, because recomputing lost history is impossible. A rook that moved away and came back no longer has castling rights, and nothing on the board says so.

`key()` builds the identity used by the repetition rule. Under the FIDE Laws, two positions are the same only if the same player is to move, the same pieces stand on the same squares, and the same moves are possible, which includes castling rights and en passant. The key therefore includes the en passant square only when an en passant capture is actually available, not after every double push. (This check uses geometric rather than fully legal moves; a pawn that could capture en passant but is pinned is the rare case it misjudges.)

### Rules: legal moves, attacks and castling

```java title="ChessDemo.java (part 4: legality, check and castling)"
/** The rules that need the whole position: castling, check, legality, game end. */
static final class Rules {
    static List<Move> pseudoLegalMoves(Position pos) {
        List<Move> moves = new ArrayList<>();
        for (int s = 0; s < 64; s++) {
            Piece p = pos.board.at(s);
            if (p != null && p.color() == pos.toMove)
                p.type().rule().addMoves(pos, s, moves);
        }
        addCastling(pos, moves);
        return moves;
    }

    static List<Move> legalMoves(Position pos) {
        Color me = pos.toMove;
        List<Move> legal = new ArrayList<>();
        for (Move m : pseudoLegalMoves(pos)) {
            Position.Undo undo = pos.make(m);                       // try it
            boolean safe = !isAttacked(pos.board, pos.board.kingOf(me), me.opponent());
            if (safe) legal.add(m);
            pos.unmake(undo);                                       // take it back
        }
        return legal;
    }

    static boolean isAttacked(Board board, int target, Color by) {
        for (int s = 0; s < 64; s++) {
            Piece p = board.at(s);
            if (p != null && p.color() == by
                    && p.type().rule().attacks(board, s, target, by)) return true;
        }
        return false;
    }

    static boolean inCheck(Position pos) {
        Color me = pos.toMove;
        return isAttacked(pos.board, pos.board.kingOf(me), me.opponent());
    }

    private static void addCastling(Position pos, List<Move> out) {
        Color me = pos.toMove, them = me.opponent();
        int rank = me == Color.WHITE ? 0 : 7, king = sq(4, rank);
        int kingside = me == Color.WHITE ? WHITE_KINGSIDE : BLACK_KINGSIDE;
        int queenside = me == Color.WHITE ? WHITE_QUEENSIDE : BLACK_QUEENSIDE;
        if ((pos.castling & (kingside | queenside)) == 0 || inCheck(pos)) return;
        Board b = pos.board;
        if ((pos.castling & kingside) != 0
                && b.at(sq(5, rank)) == null && b.at(sq(6, rank)) == null
                && !isAttacked(b, sq(5, rank), them)
                && !isAttacked(b, sq(6, rank), them))
            out.add(new Move(king, sq(6, rank), MoveKind.CASTLE, null));
        if ((pos.castling & queenside) != 0
                && b.at(sq(1, rank)) == null && b.at(sq(2, rank)) == null
                && b.at(sq(3, rank)) == null
                && !isAttacked(b, sq(3, rank), them)    // b-file may be attacked
                && !isAttacked(b, sq(2, rank), them))
            out.add(new Move(king, sq(2, rank), MoveKind.CASTLE, null));
    }

    static boolean enPassantPossible(Position pos) {
        return pseudoLegalMoves(pos).stream()
                .anyMatch(m -> m.kind() == MoveKind.EN_PASSANT);
    }

    static long perft(Position pos, int depth) {
        if (depth == 0) return 1;
        long nodes = 0;
        for (Move m : legalMoves(pos)) {
            Position.Undo undo = pos.make(m);
            nodes += perft(pos, depth - 1);
            pos.unmake(undo);
        }
        return nodes;
    }
}
```

`legalMoves` is the generate-and-filter pipeline from Step 4. `pseudoLegalMoves` collects every geometric move plus castling; the chess-programming term for these is **pseudo-legal** moves, meaning moves that obey piece movement but may leave the king in check. The filter makes each one, checks the mover's king, and unmakes it.

`isAttacked` asks every enemy piece whether it attacks the target. It is the simplest correct version: at most 16 pieces each check their geometry. The hard practice exercise replaces it with a faster version that looks outward from the target square instead.

`addCastling` encodes the castling rule completely:

- the right must still exist (neither the king nor that rook has moved, and the rook has not been captured);
- every square between king and rook must be empty — f1 and g1 for kingside; b1, c1 and d1 for queenside;
- the king must not be in check now, and must not pass through or land on an attacked square — f1 and g1 kingside, d1 and c1 queenside.

The b1 square must be empty for queenside castling but may be attacked, because only the rook passes over it. That detail is a favourite interview follow-up, and the code comment marks it.

`perft` (short for performance test) counts the positions reachable in exactly `depth` moves. It is the standard correctness test for move generators and is covered in its own section below.

### The game facade

```java title="ChessDemo.java (part 5: the game)"
enum Status { IN_PROGRESS, CHECK, CHECKMATE, STALEMATE }

static final String START = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

/** The facade players talk to: validates input, keeps history, reports results. */
static final class Game {
    private final Position pos;
    private final Deque<Position.Undo> history = new ArrayDeque<>();
    private final Map<String, Integer> seen = new HashMap<>();

    Game() { this(START); }
    Game(String fen) {
        pos = Position.fromFen(fen);
        seen.merge(pos.key(), 1, Integer::sum);
    }

    Color toMove() { return pos.toMove; }
    int ply() { return history.size(); }
    String board() { return pos.board.render(); }
    int legalMoveCount() { return Rules.legalMoves(pos).size(); }

    Status status() {
        boolean check = Rules.inCheck(pos);
        if (Rules.legalMoves(pos).isEmpty())
            return check ? Status.CHECKMATE : Status.STALEMATE;
        return check ? Status.CHECK : Status.IN_PROGRESS;
    }

    void play(String uci) {
        Status s = status();
        if (s == Status.CHECKMATE || s == Status.STALEMATE)
            throw new IllegalStateException("game over: " + s);
        Move move = Rules.legalMoves(pos).stream()
                .filter(m -> m.uci().equals(uci))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(whyIllegal(uci)));
        history.push(pos.make(move));
        seen.merge(pos.key(), 1, Integer::sum);
    }

    void undo() {
        if (history.isEmpty()) throw new IllegalStateException("nothing to undo");
        seen.merge(pos.key(), -1, Integer::sum);
        pos.unmake(history.pop());
    }

    /** Threefold repetition and the fifty-move rule let a player claim a draw. */
    Optional<String> drawClaim() {
        if (pos.halfmoveClock >= 100) return Optional.of("fifty-move rule");
        if (seen.getOrDefault(pos.key(), 0) >= 3)
            return Optional.of("threefold repetition");
        return Optional.empty();
    }

    private String whyIllegal(String uci) {
        int from = parse(uci.substring(0, 2));
        Piece p = pos.board.at(from);
        if (p == null) return "no piece on " + name(from);
        if (p.color() != pos.toMove) return "it is " + pos.toMove + "'s turn";
        int to = parse(uci.substring(2, 4));
        if (p.type() == PieceType.KING && Math.abs(file(to) - file(from)) == 2)
            return "cannot castle now";
        boolean geometric = Rules.pseudoLegalMoves(pos).stream()
                .anyMatch(m -> m.uci().equals(uci));
        return geometric ? uci + " would leave the king in check"
                         : p.type() + " on " + name(from) + " cannot reach " + name(to);
    }
}
```

`Game` is a [[d2-facade]]: players call `play`, `undo`, `status` and `drawClaim`, and never see `Position`, `Rules` or `Undo`. It owns two pieces of state the position does not have. `history` is a stack of undo records, so `undo()` pops and reverses the latest move as many times as the player likes. `seen` counts how many times each position key has occurred; `undo()` decrements the count before reversing, so taking back moves does not leave phantom repetitions.

`status()` derives the result from the position rather than storing it. **Checkmate** is "in check and no legal moves"; **stalemate** is "not in check and no legal moves", and it is a draw. Deriving the status means undo can never leave a stale "game over" flag behind.

`drawClaim()` models the two draws that the FIDE Laws let a player *claim*: the **fifty-move rule** (fifty moves by each side, so 100 plies, with no capture and no pawn move) and **threefold repetition**. They are claims, not automatic endings, so the method reports them and leaves the decision to the player or the user interface. Since the 2014 revision of the FIDE Laws, two related rules end the game automatically: **fivefold repetition** and the **seventy-five-move rule**. Adding those is the medium practice exercise.

`whyIllegal` runs only after a move has failed, so it can afford to be slow. Its order of checks matters: "no piece there" before "wrong colour" before "cannot move that way" before "would expose the king". A player told "illegal move" learns nothing; a player told "that bishop is pinned" learns the rule.

### Running it

```java title="ChessDemo.java (part 6: main)"
static void playAll(Game g, String moves) {
    for (String m : moves.split(" ")) g.play(m);
}

static String ranks(Game g, int skip, int count) {   // a few rows of the board
    return String.join("\n", g.board().lines().skip(skip).limit(count).toList());
}

static String attempt(Game g, String uci) {
    try { g.play(uci); return uci + " -> ok"; }
    catch (RuntimeException e) { return uci + " -> " + e.getMessage(); }
}

public static void main(String[] args) throws Exception {
    Game g = new Game();
    System.out.println("1. Start: " + g.legalMoveCount() + " moves, " + g.status());

    playAll(g, "e2e4 e7e5 f1c4 b8c6 d1h5 g8f6 h5f7");
    System.out.println("2. Scholar's mate: " + g.status() + ", " + g.toMove() + " to move");
    System.out.println(g.board());
    System.out.println("   " + attempt(g, "a7a6"));

    Game r = new Game();
    System.out.println("3. Rejections:");
    System.out.println("   " + attempt(r, "e3e4"));
    System.out.println("   " + attempt(r, "e7e5"));
    System.out.println("   " + attempt(r, "b1b3"));
    Game pin = new Game("4k3/4r3/8/8/8/8/4B3/4K3 w - - 0 1");
    System.out.println("   " + attempt(pin, "e2d3") + " (bishop pinned to its king)");

    Game c2 = new Game("4k3/8/8/8/8/8/5r2/R3K2R w KQ - 0 1");
    System.out.println("4. Castling: " + attempt(c2, "e1g1"));
    System.out.println("   " + attempt(c2, "e1c1"));
    System.out.println(ranks(c2, 7, 1));

    Game ep = new Game("4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1");
    playAll(ep, "d7d5");
    System.out.println("5. En passant: " + attempt(ep, "e5d6"));
    System.out.println(ranks(ep, 2, 2));
    ep.undo();
    System.out.println("   after undo:");
    System.out.println(ranks(ep, 2, 2));

    Game promo = new Game("8/4P3/8/8/8/8/k7/4K3 w - - 0 1");
    System.out.println("6. Promotion: " + promo.legalMoveCount() + " legal moves");
    System.out.println("   " + attempt(promo, "e7e8n"));
    System.out.println(ranks(promo, 0, 1));

    Game stale = new Game("7k/5Q2/6K1/8/8/8/8/8 b - - 0 1");
    System.out.println("7. " + stale.status() + ", " + stale.legalMoveCount() + " legal moves");

    Game rep = new Game();
    playAll(rep, "g1f3 g8f6 f3g1 f6g8 g1f3 g8f6 f3g1 f6g8");
    System.out.println("8. Draw claim: " + rep.drawClaim().orElse("none"));

    System.out.println("9. Perft (count of leaf positions):");
    String[][] cases = {
        {"start position", START},
        {"castling-heavy",
            "r3k2r/p1ppqpb1/bn2pnp1/3PN3/1p2P3/2N2Q1p/PPPBBPPP/R3K2R w KQkq - 0 1"},
        {"en passant and pins", "8/2p5/3p4/KP5r/1R3p1k/8/4P1P1/8 w - - 0 1"},
        {"promotions",
            "r3k2r/Pppp1ppp/1b3nbN/nP6/BBP1P3/q4N2/Pp1P2PP/R2Q1RK1 w kq - 0 1"},
    };
    for (String[] tc : cases) {
        Position p = Position.fromFen(tc[1]);
        StringBuilder line = new StringBuilder("   " + tc[0] + ":");
        for (int d = 1; d <= 3; d++) line.append(' ').append(Rules.perft(p, d));
        System.out.println(line);
    }

    GameSession session = new GameSession("alice", "bob");
    ExecutorService pool = Executors.newFixedThreadPool(2);
    CountDownLatch go = new CountDownLatch(1);
    List<Future<String>> results = new ArrayList<>();
    for (String move : List.of("e2e4", "d2d4"))   // two clicks racing for ply 0
        results.add(pool.submit(() -> {
            go.await();                          // release both at once
            return session.submit("alice", 0, move);
        }));
    go.countDown();
    int accepted = 0, rejected = 0;
    for (Future<String> f : results) {
        if (f.get().equals("ok")) accepted++; else rejected++;
    }
    pool.shutdown();
    System.out.println("10. Race at ply 0: accepted " + accepted + ", rejected " + rejected
            + "; then bob: " + session.submit("bob", 1, "e7e5"));
}
```

```output
1. Start: 20 moves, IN_PROGRESS
2. Scholar's mate: CHECKMATE, BLACK to move
8 r . b q k b . r
7 p p p p . Q p p
6 . . n . . n . .
5 . . . . p . . .
4 . . B . P . . .
3 . . . . . . . .
2 P P P P . P P P
1 R N B . K . N R
  a b c d e f g h
   a7a6 -> game over: CHECKMATE
3. Rejections:
   e3e4 -> no piece on e3
   e7e5 -> it is WHITE's turn
   b1b3 -> KNIGHT on b1 cannot reach b3
   e2d3 -> e2d3 would leave the king in check (bishop pinned to its king)
4. Castling: e1g1 -> cannot castle now
   e1c1 -> ok
1 . . K R . . . R
5. En passant: e5d6 -> ok
6 . . . P . . . .
5 . . . . . . . .
   after undo:
6 . . . . . . . .
5 . . . p P . . .
6. Promotion: 9 legal moves
   e7e8n -> ok
8 . . . . N . . .
7. STALEMATE, 0 legal moves
8. Draw claim: threefold repetition
9. Perft (count of leaf positions):
   start position: 20 400 8902
   castling-heavy: 48 2039 97862
   en passant and pins: 14 191 2812
   promotions: 6 264 9467
10. Race at ply 0: accepted 1, rejected 1; then bob: ok
```

Each numbered line is a small test of one rule:

1. The starting position has 20 legal moves: 16 pawn moves (each of 8 pawns can move one or two squares) and 4 knight moves.
2. Scholar's mate (`e4 e5 Bc4 Nc6 Qh5 Nf6 Qxf7#`) ends in checkmate: black is in check from the queen on f7, which the bishop on c4 protects, so the king cannot capture it. Any further move is refused with the game-over reason.
3. The four rejections show the four reasons in order. The last uses a position where a white bishop on e2 stands between its king on e1 and a black rook on e7. Moving the bishop is geometrically fine, but it would expose the king, so it is reported as such. No pin-detection code exists anywhere; the make-test-unmake filter catches it.
4. A black rook on f2 attacks f1, a square the king must cross to castle kingside, so `e1g1` is refused. Queenside castling crosses d1 and c1, which are safe, so `e1c1` succeeds and the rook lands on d1, as the printed first rank shows.
5. Black plays `d7d5`, passing the white pawn on e5. White captures en passant with `e5d6`: the white pawn lands on d6 and the black pawn on d5 disappears, even though nothing stood on d6. Undo puts both pawns back exactly.
6. A white pawn on e7 has 4 promotion moves (`e7e8q`, `e7e8r`, `e7e8b`, `e7e8n`) plus 5 king moves. Promoting to a knight works.
7. Black's king on h8 is not attacked but every square around it is, and black has no other pieces: stalemate.
8. Both knights going out and back twice recreates the starting position for the third time, so either player may claim a draw.
9. The perft counts match the published reference values (see the next section).
10. Two requests race for the first move; exactly one is accepted. This uses `GameSession`, explained in the concurrency section.

## Dry run: what make and unmake change

The en passant scenario in test 5 is the move that changes the most state while looking the most innocent. Here is the position's state through it, starting from FEN `4k3/3p4/8/4P3/8/8/8/4K3 b - - 0 1`.

| Step | Board change | `toMove` | `enPassant` | `halfmoveClock` | Undo record pushed |
|---|---|---|---|---|---|
| Start | white pawn e5, black pawn d7 | BLACK | -1 | 0 | — |
| `make(d7d5)` (double push) | pawn d7 → d5 | WHITE | d6 (the skipped square) | 0 (pawn move) | moved = black pawn, captured = none, old ep = -1 |
| Pawn rule for e5 | sees d6 equals `enPassant` | — | — | — | adds `e5d6` of kind EN_PASSANT |
| `make(e5d6)` | pawn e5 → d6; **pawn on d5 removed** | BLACK | -1 | 0 (capture) | moved = white pawn, captured = black pawn on d5, old ep = d6 |
| `unmake` | pawn d6 → e5; black pawn back on d5 | WHITE | d6 (restored) | 0 | popped |

Two details deserve attention. The captured pawn comes back to `capturedOn` (d5), not to the move's destination (d6); storing that square in the undo record is what makes the reversal exact. And the restored `enPassant` value is d6: after undo, white is again allowed to capture en passant, exactly as before. If `unmake` recomputed instead of restoring, it could not know that.

```quiz
Q: Why does `MovementRule` have a separate `attacks` method instead of reusing `addMoves` to decide whether a square is attacked?
- [ ] `addMoves` is too slow to call during check detection
- [x] A pawn attacks diagonally but moves straight, and it attacks an empty diagonal square it could not move to
- [ ] Kings cannot be captured, so `addMoves` never lists the king's square
- [ ] Sliding pieces attack squares beyond the first blocker
> For a pawn on e4, `addMoves` lists e5 (and captures only where an enemy stands), while it attacks d5 and f5 whether or not they are occupied. A king may not step onto d5 even if d5 is empty, so check detection needs the attack answer. Speed is not the reason, and sliders stop at the first blocker for both questions.
```

## Checking for check

Everything legal in chess comes back to one question: is a given square attacked by a given side? It is asked for the king after every trial move, for each square the king crosses when castling, and to decide between checkmate and stalemate.

The pin example in test 3 shows why trying the move is so effective. To decide in advance which pieces are pinned, a program must trace every line from its own king outward, find own pieces with an enemy slider behind them, and then restrict those pieces to moves along the pin line. Engines do this, because it is faster. But there are corner cases that defeat a naive pin detector: en passant can remove *two* pawns from a rank at once (the capturing pawn moves off it and the captured pawn disappears from it), exposing the king along that rank; a king moving away from a slider along the same line stays in check; a discovered check arises when your own piece steps out of a line. The make-test-unmake filter handles all of these without special code, because it looks at the board after the move, where the truth is visible.

The cost is speed: for each of about 30 to 40 candidate moves, the filter makes the move and runs an attack test. For a game played by humans that is negligible. For an engine searching millions of positions per second, it matters, which is why the alternatives table below lists pin-aware generation.

```mermaid title="How status is derived after each move"
stateDiagram-v2
    [*] --> InProgress
    InProgress --> Check: opponent's king attacked
    Check --> InProgress: check answered
    InProgress --> Stalemate: no legal moves, not in check
    Check --> Checkmate: no legal moves, in check
    InProgress --> DrawClaimable: threefold or fifty-move
    DrawClaimable --> InProgress: play continues
    Checkmate --> [*]
    Stalemate --> [*]
```

Notice that check is not an ending: it is a state the next move must resolve. Checkmate and stalemate differ only in whether the side with no moves is in check, which is why the code derives both from the same two facts.

## Testing a move generator with perft

How do you know a move generator is correct? Playing a few games proves little: the bugs hide in rare cases, such as castling after the rook was captured, en passant that exposes a king, or promotion with capture. Chess programmers solved this with **perft**: count every leaf position reachable in exactly *n* moves and compare with numbers computed independently by many engines.

For the starting position, the counts are 20 after one move, 400 after two (each of white's 20 moves allows 20 black replies), 8,902 after three and 197,281 after four. The other positions in test 9 are standard ones from the chess-programming community, chosen because they stress specific rules: the *castling-heavy* position (widely known as "Kiwipete") has many castling, capture and promotion options, the *en passant and pins* position has an en passant capture that would expose the king, and the *promotions* position has many promotion choices with captures. The demo's depth-3 numbers match the reference values for all four; at depth 4 this implementation also produces the published counts (197,281; 4,085,603; 43,238; and 422,333), which takes about two seconds on a desktop JVM.

Why is perft so effective? A wrong rule changes the count. If castling were allowed through an attacked square, the castling-heavy count would be too high; if en passant forgot to remove the captured pawn, later counts would diverge; if promotion produced only queens, the promotions count would be too low. When a count is wrong, chess programmers use a **divide**: print the perft count under each first move, compare with a trusted engine, and recurse into the move whose count differs until the faulty position is found.

> [!INTERVIEW] What testing looks like in this design
> "Unit tests for each rule with small FEN positions: a pinned piece, castling through check, en passant, promotion. Then perft against published counts, which exercises every rule in combination. A table of FEN strings and expected counts is the cheapest high-confidence test you can write for a rules engine."

```quiz
Q: From the starting position, white has 20 legal moves and black has 20 replies to each. Perft counts 400 positions at depth 2 but 8,902 at depth 3. Why is depth 3 not 20 × 20 × 20 = 8,000?
- [ ] The perft function double-counts transpositions
- [x] After the first two moves, white's options depend on the position — opened lines give bishops and the queen new moves, so the average reply count rises above 20
- [ ] Some black replies put white in check, adding moves
- [ ] Captures produce two moves each
> At depth 2 both sides are still choosing from the untouched starting set, so the count is exactly 20 × 20. After e4 and e5, for example, white's bishop and queen have new squares, so white has more than 20 replies in most positions; 8,902 / 400 is about 22.3 moves on average. Perft counts move sequences, so transpositions are counted separately by design.
```

## Concurrency: an online game

A local game has one thread and no concurrency. An online game has two clients sending moves to a server, and three things go wrong without care. A player double-clicks and sends two different moves for the same turn. A move arrives from a client whose view is out of date because the opponent has already moved. A client times out waiting for a reply and resends a move the server already applied.

All three are solved by making each move submission name the state it was based on: the **ply** (half-move number) the client saw. The server accepts a move only if the game is still at that ply, and it applies submissions to one game one at a time.

```java title="ChessDemo.java (part 7: an online game session)"
/** One online game: moves from two clients are applied one at a time, in order. */
static final class GameSession {
    private final Game game = new Game();
    private final String white, black;
    GameSession(String white, String black) { this.white = white; this.black = black; }

    synchronized String submit(String player, int expectedPly, String uci) {
        if (expectedPly != game.ply()) return "stale: game is at ply " + game.ply();
        String owner = game.toMove() == Color.WHITE ? white : black;
        if (!player.equals(owner)) return "not your turn";
        try {
            game.play(uci);
            return "ok";
        } catch (IllegalArgumentException | IllegalStateException e) {
            return "rejected: " + e.getMessage();
        }
    }
}
```

`synchronized` makes the check "is the game at the expected ply?" and the update "apply the move" one atomic step for this session. Without it, both racing requests could read ply 0, both pass the check, and both apply a move, leaving white with two moves in a row. Test 10 starts two threads that submit `e2e4` and `d2d4` for ply 0 at the same moment: which one wins depends on thread scheduling and can differ between runs, but the counts printed (one accepted, one rejected) cannot. The ply check is a form of **optimistic concurrency control**, the same idea as a version column in a database row (see [[c8-optimistic-locking]]); `synchronized` is the per-game lock that makes it safe inside one process (see [[c3-check-then-act]] and [[c3-synchronized]]).

| Approach | How a move is serialised | Latency | Correctness under races | Complexity | Choose this when |
|---|---|---|---|---|---|
| Lock per game, in memory (this demo) | `synchronized` on the session object | Lowest | Correct within one server process | Low | Each game lives on one server, and the server can route all of a game's traffic to it |
| Single-threaded actor per game | Moves queued to one mailbox, processed in order | Low | Correct; no shared locks at all | Medium | Many games per server; a framework with actors or per-key queues is available |
| Conditional database update | `UPDATE games SET ply = ply + 1 ... WHERE id = ? AND ply = ?` | Higher (a round trip) | Correct across many servers | Medium | Any server may receive any game's moves |

### What happens when things fail

**A client disconnects mid-game.** Nothing in the game state changes. The opponent's moves are still accepted, and the game's clock (an extension) keeps running for the disconnected player. On reconnecting, the client fetches the current position and ply and continues; because every submission carries the expected ply, a client cannot accidentally act on its stale pre-disconnect view.

**A client resends a move after a timeout.** The first request was applied and the reply was lost. The resend carries the old ply, so it is rejected as stale rather than applied twice. A friendlier server also returns the current ply and last move, so the client recognises that its own move went through; attaching a request ID makes this precise (see [[c12-idempotency]]).

**The server crashes between applying a move and saving it.** If the server acknowledges a move before it is durable, a restart loses it while the player believes it was made. The fix is ordering: append the move to durable storage first, then apply it to memory and acknowledge. Because a chess game is fully determined by its starting position and its move list, the stored list is enough to rebuild the state after a crash by replaying every move. That is **event sourcing** in its simplest form (see [[d5-event-sourcing]]), and it is how saved games already work: a Portable Game Notation (PGN) file is a move list, not a board.

**Both players' clocks.** Time must be measured on the server, not trusted from clients, or a client could claim it spent no time thinking. Real servers commonly add a small allowance for network delay; the exact policy varies by platform.

```quiz
Q: In the online session, white double-clicks and two requests, `e2e4` and `d2d4`, both carrying expected ply 0, arrive at the same moment. Which design guarantees exactly one is applied when the game's state lives in one server process?
- [ ] Validate each move against the legal-move list before applying it
- [ ] Mark the `Game` fields `volatile`
- [x] Make the ply check and the move application one atomic step, for example a per-game lock around both
- [ ] Reject the second request if it arrives within 100 milliseconds of the first
> Both moves are legal, so validation alone accepts both. `volatile` makes writes visible but does not make check-then-act atomic. A timing window is a guess that fails under load. Holding one lock across "is the game still at ply 0?" and "apply the move" means the second request sees ply 1 and is rejected as stale.
```

## Extending the design

Interviewers rarely stop at the rules. These are the common extensions, with where each change lands.

- **A computer player.** Introduce `interface Player { Move choose(Position position); }` with `HumanPlayer` and `EnginePlayer` implementations (Strategy again). The engine searches with minimax and alpha-beta pruning over `legalMoves`, `make` and `unmake`; the same backtracking shape as `perft`. Minimax is taught in [[d3-tic-tac-toe]]; chess needs a depth limit and an evaluation function (material count is the classic first one) because the tree is far too large to search to the end. Shannon's well-known 1950 estimate put the number of possible chess games at around 10^120.
- **Human notation.** Standard Algebraic Notation (SAN), such as `Nf3`, `exd5` or `O-O`, names the piece and the destination and adds the starting file or rank only when two identical pieces could reach the same square. Convert by generating legal moves and finding the one that matches; never parse SAN without the position.
- **Clocks.** A `Clock` per player that starts when the opponent's move is applied and stops when the player's own move is accepted. An expired flag is another game-over status, so `status()` gains a case.
- **Spectators and live boards.** An [[d2-observer]] on `Game` publishes each applied move. Online, this becomes a push channel such as a WebSocket (see [[d6-websockets]]).
- **Variants.** Chess960 shuffles the back rank, so castling must work from any king and rook squares; that touches `addCastling`, `moveCastlingRook` and `rightsLostAt`, which currently hard-code e1, a1 and h1. Fantasy pieces are new movement-rule combinations.
- **Saving and loading.** FEN for a position, PGN for a game. `fromFen` already exists; a matching `toFen` is a small addition and makes tests readable.

## In real systems

Chess software splits into a small number of programs. A **rules core** like the one in this lesson is used by game servers and user interfaces to validate moves and detect endings; it values clarity and correctness. **Engines** such as Stockfish search for the best move; they use **bitboards** (one 64-bit integer per piece type and colour, so a set of squares is a bit mask and many rules become shifts and ANDs) plus precomputed attack tables, because they evaluate many millions of positions per second. An engine talks to a user interface through a text protocol (UCI is the common one), which is why the coordinate notation in this lesson is useful beyond the demo.

**Game servers** hold active games in memory for speed, route each game's traffic to the process that owns it, store each game as a move list, measure clocks on the server, and push moves to both players and any spectators over persistent connections. The class design here is what lives inside one game on such a server; routing, storage and push delivery belong to high-level design, as described in [[d4-hld-vs-lld]].

## Trade-offs and alternatives

| Decision | Choice here | Alternative | When the alternative wins |
|---|---|---|---|
| Piece behaviour | Three movement-rule strategies composed into six types | Six subclasses, or one `switch` | Subclasses: the interviewer expects them or pieces gain unique abilities. `switch`: tight engine code |
| Board representation | `Piece[64]` array | 0x88 or a 10×12 "mailbox" with sentinel borders; bitboards | Mailbox: cheaper off-board checks. Bitboards: engines needing speed |
| Legality | Make, test king, unmake | Copy the board per trial; pin-aware generation | Copy: immutable positions shared across threads. Pin-aware: engines, where the filter dominates run time |
| Undo | Undo records on a stack (Command) | Store a full position snapshot per move | Snapshots: simpler, fine when memory is cheap and positions are small |
| Status | Derived on demand | Stored and updated after each move | Stored: when status is read far more often than moves are made |
| Repetition | Count string keys in a map | Zobrist hashing (a 64-bit hash updated incrementally per move) | Engines and long games, where building a 70-character key per move is wasteful |

The trade-off that runs through all of these is clarity against speed. For a game played by people, the slow-but-obvious choice is right at every row, and the code is easier to test and explain. For an engine, nearly every row flips. Saying which product you are designing for is the most important sentence in the answer.

## Common mistakes

**Putting king safety in the pieces.** A `Knight.getMoves` that tries to exclude moves exposing the king needs the whole board and the enemy's attacks, which means the knight now knows everything. Keep pieces to geometry and filter for king safety in one place.

**Using move generation for attack detection.** It works for every piece except the pawn, which captures diagonally but moves straight. The bug lets a king step in front of a pawn's diagonal. Give pawns a separate attack rule.

**Storing a piece's square inside the piece as well as on the board.** Two sources of truth drift apart, typically after a capture, castling or undo. Let the board be the only place that knows where pieces are.

**Forgetting history.** Castling rights cannot be derived from the board (a rook that moved and came back has lost them) and the en passant chance lasts one move. Store both in the position and restore them on undo rather than recomputing.

**Getting castling's attacked squares wrong.** The king may not be in check, pass through an attacked square or land on one. The rook's path does not matter for attacks, so on the queenside b1 must be empty but may be attacked.

**Removing the wrong pawn in en passant.** The captured pawn is beside the capturing pawn, not on the destination square. Forgetting this leaves a ghost pawn on the board and makes perft counts diverge.

**Treating stalemate as a win.** No legal moves and not in check is a draw. Checkmate and stalemate need the same two facts; deriving both from them avoids the mistake.

> [!MISTAKE] Spending the interview on the AI
> Candidates who know some chess sometimes start with minimax and evaluation functions. The question is a design question: board, pieces, moves, legality, game state. Mention the AI as an extension that plugs in through a `Player` interface, and build it only if asked.

## Interview perspective

A 45-minute chess interview rewards this pacing: about five minutes agreeing scope (full rules or not, local or online, AI or not), ten minutes on entities, responsibilities and a class diagram, twenty minutes coding move generation, the king-safety filter and `play`, and the rest on special rules, endings and extensions. If time is short, code sliders, leapers and the filter, and describe castling and en passant precisely in words; a correct description beats a buggy implementation.

> [!INTERVIEW] What a strong answer sounds like
> "Pieces differ in behaviour, so I'll use polymorphism, but there are really three movement shapes — slide, leap and pawn — so each piece type composes a movement rule. Pieces only know geometry. A `Rules` class generates pseudo-legal moves, adds castling, and keeps a move only if after making it our king isn't attacked; that one filter covers pins, discovered checks and the en passant edge case. The position stores castling rights and the en passant square because the board alone can't tell you them, and `make` returns an undo record so the same position can be searched and taken back. I'd test it with FEN unit tests and perft counts."

Questions to be ready for, and what a good answer covers:

- **What are the main classes, and why does each exist?** Game (facade and history), Position (state that affects legality, make/unmake), Board (placement), Rules (legality, check, castling, endings), MovementRule and its three implementations (geometry), Piece and Move (values).
- **Subclass per piece or not?** Behaviour varies, so polymorphism is justified; three movement shapes cover six pieces, so composing rules avoids duplication. Either answer is acceptable if justified.
- **How do you detect check? Checkmate? Stalemate?** Is the king's square attacked by the other side; no legal moves and in check; no legal moves and not in check.
- **How do you stop a pinned piece from moving?** Make the move, test whether the own king is attacked, unmake. Optionally: engines precompute pins for speed.
- **Walk me through castling's conditions.** Rights not lost, squares between empty, king not in check, king does not pass through or land on an attacked square; the rook moves too; rights are lost when the king or that rook moves or the rook is captured.
- **How does undo work?** Each move returns a record of what it changed (captured piece and square, previous castling rights, en passant square and clock); undo restores it. Command pattern.
- **How would you add an AI?** A `Player` strategy; minimax with alpha-beta and a depth limit over make/unmake.
- **How do you test it?** Small FEN positions per rule, then perft against reference counts, then divide to locate a mismatch.
- **Two players online, moves arriving at once?** Per-game serialisation plus an expected-ply check; persist the move list before acknowledging; rebuild by replay.

Common mistakes that cost candidates: a single `isValidMove` method with a 200-line `switch`; king safety inside the piece classes; no plan for castling and en passant history; confusing stalemate with checkmate; and saying "add a lock" for the online case without naming what must be atomic.

## Practice

Each exercise extends `ChessDemo`. Try it before opening the hint, and compare with the solution afterwards.

### Easy: insufficient material

Some positions cannot end in checkmate whatever either side does. The simplest are king against king, and king and one bishop or one knight against a lone king. Write `static boolean insufficientMaterial(Board board)` that recognises exactly these three cases.

> [!HINT] Hint
> Ignore the kings. Collect the types of every other piece on the board, whatever its colour. What must that collection look like in each of the three cases?

**Solution.** Collect every non-king piece. An empty list is king against king; a list of one bishop or one knight is the other two cases. Anything else (a pawn, a rook, a queen, two knights, pieces on both sides) returns `false`.

```java
static boolean insufficientMaterial(Board board) {
    List<PieceType> others = new ArrayList<>();
    for (int s = 0; s < 64; s++) {
        Piece p = board.at(s);
        if (p != null && p.type() != PieceType.KING) others.add(p.type());
    }
    if (others.isEmpty()) return true;                              // king against king
    return others.size() == 1                                       // one minor piece
            && (others.get(0) == PieceType.BISHOP || others.get(0) == PieceType.KNIGHT);
}
```

Added to `ChessDemo` and called on the boards of four FEN positions (kings only; kings and a bishop; kings and a rook; kings and two knights), it prints `true true false false`. Two knights return `false`, which is right for this rule: checkmate with two knights is possible if the defender blunders, even though it cannot be forced. The full FIDE notion is a **dead position**, where no sequence of legal moves can lead to mate; that is broader (for example, kings plus bishops that all stand on squares of one colour), and you could extend the method to it.

### Medium: automatic draws

Since 2014, the FIDE Laws end the game automatically, without a claim, on **fivefold repetition** and after **seventy-five moves** by each side (150 plies) with no capture and no pawn move. A checkmate delivered on the move that reaches 150 plies still counts as checkmate. Add `DRAW_75_MOVES` and `DRAW_FIVEFOLD` to `Status`, make `status()` report them, and make `play` refuse moves once the game is drawn.

> [!HINT] Hint
> The data already exists: `pos.halfmoveClock` and the `seen` map. The subtle part is order: which check must come first so that a mate on the 150th ply is still reported as checkmate?

**Solution.** Check for "no legal moves" first, so checkmate and stalemate take precedence, then the two automatic draws. `play` then refuses any status other than in progress or check.

```java
enum Status { IN_PROGRESS, CHECK, CHECKMATE, STALEMATE, DRAW_75_MOVES, DRAW_FIVEFOLD }

// inside Game
Status status() {
    boolean check = Rules.inCheck(pos);
    if (Rules.legalMoves(pos).isEmpty())
        return check ? Status.CHECKMATE : Status.STALEMATE;
    if (pos.halfmoveClock >= 150) return Status.DRAW_75_MOVES;
    if (seen.getOrDefault(pos.key(), 0) >= 5) return Status.DRAW_FIVEFOLD;
    return check ? Status.CHECK : Status.IN_PROGRESS;
}

// first lines of play(...)
Status s = status();
if (s != Status.IN_PROGRESS && s != Status.CHECK)
    throw new IllegalStateException("game over: " + s);
```

Three checks confirm it. Repeating `g1f3 g8f6 f3g1 f6g8` four times from the start reaches the starting position for the fifth time: the status is `DRAW_FIVEFOLD` and `e2e4` is refused with `game over: DRAW_FIVEFOLD`. From FEN `4k3/8/8/8/8/8/8/R3K3 w - - 149 100`, the status is `IN_PROGRESS`; after the quiet move `a1a2` the clock reaches 150 and the status becomes `DRAW_75_MOVES`. From `4k3/R7/8/8/8/8/8/1R2K3 w - - 149 100`, the move `b1b8` is checkmate on the 150th ply, and `status()` reports `CHECKMATE` because that check runs first.

### Hard: a faster attack test

`isAttacked` asks all 16 enemy pieces whether they attack the target, and each slider walks its rays. Rewrite it to look outward *from the target square* instead: check the eight knight squares for an enemy knight, the eight neighbours for the enemy king, the two squares an enemy pawn would attack from, and the eight rays for the first piece met. Prove it correct with perft.

> [!HINT] Hint
> Attacks are symmetric in geometry: a knight on g5 attacks f7 exactly when a knight jump from f7 lands on g5. For rays, walk from the target until the first piece: on a straight ray, an enemy rook or queen there attacks the target; on a diagonal, an enemy bishop or queen. For pawns, a white pawn attacking the target stands one rank *below* it.

**Solution.** Each check reuses the direction tables from `Movement`. The pawn rank uses `by.forward()`: an attacking pawn of colour `by` moves towards the target, so it stands one step behind it from that side's point of view.

```java
static boolean isAttackedFast(Board b, int target, Color by) {
    int tf = file(target), tr = rank(target);
    for (int[] o : Movement.KNIGHT_JUMPS)
        if (holds(b, tf + o[0], tr + o[1], by, PieceType.KNIGHT)) return true;
    for (int[] o : Movement.ALL)
        if (holds(b, tf + o[0], tr + o[1], by, PieceType.KING)) return true;
    int pawnRank = tr - by.forward();          // attacking pawns stand one step "behind"
    if (holds(b, tf - 1, pawnRank, by, PieceType.PAWN)
            || holds(b, tf + 1, pawnRank, by, PieceType.PAWN)) return true;
    return slides(b, tf, tr, Movement.STRAIGHT, by, PieceType.ROOK)
            || slides(b, tf, tr, Movement.DIAGONAL, by, PieceType.BISHOP);
}

static boolean holds(Board b, int f, int r, Color c, PieceType t) {
    if (!onBoard(f, r)) return false;
    Piece p = b.at(sq(f, r));
    return p != null && p.color() == c && p.type() == t;
}

static boolean slides(Board b, int f0, int r0, int[][] dirs, Color by, PieceType slider) {
    for (int[] d : dirs) {
        for (int f = f0 + d[0], r = r0 + d[1]; onBoard(f, r); f += d[0], r += d[1]) {
            Piece p = b.at(sq(f, r));
            if (p == null) continue;
            boolean attacker = p.type() == slider || p.type() == PieceType.QUEEN;
            if (p.color() == by && attacker) return true;
            break;                                   // first piece on the ray blocks it
        }
    }
    return false;
}
```

With `Rules.isAttacked` delegating to `isAttackedFast`, perft gives exactly the same counts as before: 197,281 for the start position at depth 4, and 97,862, 2,812 and 9,467 for the other three positions at depth 3. Identical counts across those positions are strong evidence the two versions agree, including for pawns of both colours, blocked rays and queens on both kinds of ray. The new version examines at most 18 single squares plus 8 rays, and does not depend on how many pieces the enemy has. The design cost is that piece geometry is now described in two places — the movement rules and this method — so a new fairy piece must be added to both; that is the usual price of a specialised fast path, and it is why perft is worth keeping as a regression test.

```quiz
Q: A teammate proposes letting `Rules` decide pins in advance ("pieces on a line between our king and an enemy slider may only move along that line") instead of make-test-unmake. Which case would a naive version of that rule get wrong?
- [ ] A knight that is pinned to its king
- [ ] A queen moving along the pin line to capture the pinning rook
- [x] An en passant capture that removes two pawns from the king's rank and exposes it to a rook
- [ ] A bishop that is pinned diagonally
> Before the capture, the king's rank holds two pawns between it and the rook, so neither pawn counts as pinned under the one-piece rule. En passant then removes both from that rank at once, and the king is exposed. The other three cases are what a pin rule is designed for. Make-test-unmake handles every one of them, because it inspects the board after the move.
```

## Quick revision {#quick-revision}

- Scope first: full rules or subset, local or online, AI or not, which endings.
- Three layers: piece geometry → position-wide rules (castling, en passant, king safety) → game bookkeeping (turn, history, repetition, status).
- Pieces differ in behaviour, but only three movement shapes exist: slider (B, R, Q), leaper (N, K), pawn. Compose piece types with movement-rule strategies; queen = rook + bishop directions.
- Pieces hold colour and type only; the board alone knows where they stand.
- Pawns need a separate attack rule: they move straight, attack diagonally, and attack empty squares.
- Legal moves = pseudo-legal moves filtered by make → is own king attacked? → unmake. Covers pins, discovered checks and the en passant exposure.
- Position = board + side to move + castling rights + en passant square + half-move clock + full-move number (the six FEN fields).
- `make` returns an undo record (captured piece and its square, old rights, old en passant, old clock); `unmake` restores rather than recomputes.
- Castling: rights intact, path empty, king not in check and not crossing or landing on an attacked square; b1/b8 may be attacked.
- En passant: only on the very next move; the captured pawn is beside the mover, not on the destination.
- Checkmate = in check and no legal moves; stalemate = not in check and no legal moves (a draw).
- Draw claims: threefold repetition, fifty-move rule (100 plies). Automatic since 2014: fivefold repetition, seventy-five-move rule (mate takes precedence).
- Test with perft: start position 20, 400, 8,902, 197,281.
- Online: per-game serialisation plus expected-ply check; persist the move list before acknowledging; rebuild by replay.

## Key takeaways {#key-takeaways}

- Use inheritance or strategies where behaviour differs, and look for the real number of behaviours: six chess pieces have three movement shapes.
- Rules that need the whole board, such as king safety and castling, belong to a class that sees the whole position, not to the pieces.
- Generating candidate moves and filtering by "is my king attacked after this?" is one simple rule that covers pins, discovered checks and en passant edge cases.
- History that the board cannot show (castling rights, en passant, repetition counts) must be stored explicitly and restored exactly on undo.
- A rules engine is only as good as its tests: small FEN cases per rule, then perft against published counts.
- Online play adds one requirement to the design: each move names the ply it was based on, and the check and the move happen as one atomic step.
