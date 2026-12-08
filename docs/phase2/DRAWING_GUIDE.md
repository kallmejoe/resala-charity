# Hand-Drawing Guide — Resala Class Diagrams

## How we will work

1. I give you one small drawing step.
2. You draw it with a pencil.
3. Reply **done**, ask a question, or send a photo for review.
4. I update `DRAWING_PROGRESS.md` and give you the next step.

Do not rush and do not draw ahead unless you want to practice separately.

## Materials

- A3 paper for the Integrated System diagram, landscape orientation
- A4 or A3 paper for the smaller diagrams
- Pencil and eraser first; pen only after everything is checked
- Ruler
- Optional: different colors for UI, services, patterns, and infrastructure

## Main rule

For the **Integrated System** page, draw **class-name boxes only**.
Fields and important methods belong in the smaller pattern diagrams.
This keeps the main page readable.

## UML rules we will use

### Class box

When details are required, use three compartments:

```text
+------------------+
| ClassName        |
+------------------+
| - field: Type    |
+------------------+
| + method(): Type |
+------------------+
```

- `+` public
- `-` private
- `#` protected
- `{static}` static

### Relationships

```text
Interface <|.. Class    implementation: dashed line, hollow triangle
Parent   <|-- Child     inheritance: solid line, hollow triangle
A --> B                 A uses B
A ..> B                 A creates or temporarily depends on B
A o-- B                 A owns a collection of B
```

The hollow triangle always points to the **parent interface/class**.
The hollow diamond sits at the **owner** side.
Multiplicities such as `1`, `0..1`, and `0..*` go near the ends of associations.

## Pages and order

1. Integrated System — the full wiring map
2. Domain Model
3. Authentication and Role Routing
4. Core + Singleton
5. Factory Method
6. Decorator
7. Observer
8. Strategy
9. Command
10. Adapter
11. Template Method
12. Iterator
13. State
14. Proxy
15. Online Donation Workflow
16. Event Notification Workflow
17. Admin Operation Workflow

## Integrated System page zones

Use this as a loose layout, not a exact grid:

```text
                       JavaFX / Application

  Authentication       Donations/Payments       Events/Communication
  Administration       Commands/Reports         Other Modules

                       Core / Database
```

We will place classes individually and leave room before drawing arrows.

## Checking each page

Before calling a page complete, ask:

- Are class names spelled consistently?
- Do inheritance triangles point to the parent?
- Are implementation arrows dashed?
- Are multiplicities on the correct ends?
- Can every pattern be found without searching through unrelated details?
- Can you explain each arrow aloud?
- For every pattern step, always state the **canonical component names**
  (for example Subject/Observer, Context/Strategy, Target/Adapter) before drawing.
