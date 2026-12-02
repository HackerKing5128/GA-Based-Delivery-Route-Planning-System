# Genetic Algorithm-Based Delivery Route Planning System

GLA University · B.Tech. Computer Science & Engineering · Group G325 · 2026–27

Given a warehouse and a set of deliveries, which visiting order keeps the travel cost low? This Soft Computing project uses a Genetic Algorithm (GA) implemented in Java to search for efficient routes. The broader project also considers how to assign deliveries when several vehicles have different carrying capacities. [Project synopsis (PDF)](docs/G325-Synopsis.pdf)

## How route planning works

The planner starts with predefined delivery locations and a matrix of travel costs between them. In the single-vehicle prototype, each candidate route is an ordering of the deliveries. The engine scores the complete round trip, selects promising parents, and creates new orders through crossover and mutation. Elitism carries the strongest candidates into the next generation. The planner returns the best route it encountered during the run.

The original input order gives the team a simple baseline. Both routes use the same warehouse, deliveries, and cost matrix, so their costs can be compared directly.

## Development milestones

| Stage | Expected outcome | Status |
| --- | --- | --- |
| Single-vehicle engine | Visit each delivery once and return to the warehouse. Minimize 2D Euclidean distance and report the route, improvement, execution time, validity, and convergence. | Implemented and tested |
| First presentation demo | Run the same Java optimizer from the terminal and a local browser. Compare both routes, adjust GA settings, and inspect convergence. | Working and tested across five datasets ranging from 8 to 50 deliveries |
| Vehicle assignment and capacity | Use package weights and vehicle capacities to assign deliveries, check whether each vehicle can carry its load, and evaluate the resulting routes. | Broader target in the synopsis, with detailed scope to confirm |
| Application interface | Let users configure delivery inputs and GA settings, inspect routes, and visualize how cost and fitness change over generations. | Planned. Spring Boot is a candidate for integration. Interface and storage choices remain open. |
| Evaluation | Compare the GA with the baseline on predefined scenarios and repeat runs with different seeds. Report route cost, time, variation across runs, and capacity feasibility when vehicle assignment is available. | Initial single-vehicle experiments are available. Broader evaluation is planned. |

The synopsis also proposes a stretch experiment: change selected travel costs during a simulated disruption, then replan the unfinished deliveries and compare the outcome with following the original route.

## Run the milestone demo

Use PowerShell from the repository root and a JDK that supports Java 17. Adjust the first line to your JDK installation. These commands were tested with JDK 22.0.1.

```powershell
$jdk = 'C:\Program Files\Java\jdk-22\bin'
$sources = (Get-ChildItem src,test -Recurse -Filter *.java).FullName
& "$jdk\javac" --release 17 -d out $sources
& "$jdk\java" -cp out planner.ga.EngineTest
Get-Content examples/deliveries.txt -TotalCount 11 | & "$jdk\java" -cp out planner.app.Main - 42
```

The last command reads the warehouse and ten deliveries. With seed 42 the input-order distance is 156.125911 units and the best route costs 67.898882 units. The console prints both routes, their costs, percentage improvement, GA execution time, validity, and the generations when the best distance decreased.

## Try your own locations or settings

### Run the offline browser demo

After compiling from the repository root with the commands above, start the local Java server in PowerShell.

```powershell
& "$jdk\java" -cp out planner.demo.DemoServer 8181
```

Open [the local demo](http://127.0.0.1:8181/) on the same computer. Keep the server terminal open and press Ctrl+C there to stop it. If the port is busy, supply another port and open the corresponding address. The JDK serves the page and runs the same optimizer as the console. All page assets are included in the checkout.

For the presentation, choose **first-ten.txt**, keep seed **42**, and click **Run optimization**. Expand **Visiting order** under either plot to see the complete route. On larger datasets the plots omit individual labels to keep line crossings visible. The chart shows the best distance seen through each generation.

After a run, click **Copy terminal command**. Paste it into PowerShell in the repository root with Java 17 or newer on PATH. The command uses the file, seed and six GA settings from the displayed result, including when you have pending slider changes.

In a second PowerShell window at the repository root, compare the terminal result or run the automated comparison across all files.

```powershell
$jdk = 'C:\Program Files\Java\jdk-22\bin'
& "$jdk\java" -cp out planner.app.Main examples/first-ten.txt 42
.\test\Compare-Demo.ps1 -Java "$jdk\java"
```

| Delivery file | Stops | Layout |
| --- | ---: | --- |
| warehouse-ring.txt | 8 | Ring around a central warehouse |
| first-ten.txt | 10 | First ten deliveries from the original milestone fixture |
| deliveries.txt | 20 | Full original fixture |
| three-clusters.txt | 30 | Three groups, with the input order alternating between groups |
| scattered-stops.txt | 50 | Scattered points across a wider coordinate range |

To add another scenario, place a UTF-8 `.txt` file in `examples` and reload the page. The server counts deliveries from the file. The browser and console share the file reader, cost calculation, optimizer and metrics through `RouteRun.execute`. The browser draws the result returned by Java. With the same seed and GA settings, the route, costs and convergence history are reproducible. Elapsed time varies with each execution.

### Vary one parameter during the presentation

Choose the 50-stop scattered scenario and keep seed 42. Set generations to 0 and run once to see the best initial shuffle. Change only generations to 25 and then 500 to show how much further the same search progresses. The chart and settings below it describe the last completed run. Click **Defaults** to restore the six GA parameters while keeping the file and seed.

Each slider also accepts a typed value in the box beside its label. Crossover and mutation are probabilities from 0 to 1. Tournament size cannot exceed the population, and elite count must be smaller than the population. For interactive use the browser supports populations of 2–500 and generation limits of 0–2000. These display limits apply to the demo server. The console retains its original settings range.

With the server running, add `-CustomSettings` to the comparison script to check all delivery files with population 35, 25 generations, crossover 0.75, mutation 0.25, tournament size 4 and one elite.

### Console input and settings

Use a UTF-8 file with one space-separated `ID X Y` per line. Put the warehouse first, followed by at least one delivery. IDs must be unique and coordinates finite. Blank lines are skipped. Distances are in coordinate units.

```powershell
& "$jdk\java" -cp out planner.app.Main examples/deliveries.txt 42 100 500 0.90 0.05 3 2
```

After the file path, the arguments are seed, population size, generations, crossover probability, mutation probability, tournament size, and elite count. The values shown are the defaults. Supply just the file, the file and seed, or the full set. Use `-` in place of the path to read standard input.

## Project layout

The model, distance matrix and validator live in `src/planner/model`. The optimizer and its settings live in `src/planner/ga`. The console calls the optimizer through `GeneticAlgorithm.optimize(matrix, settings, seed)`, the same entry point a future application can use.

For a worked route, a crossover example, and the measured milestone results, see [How the GA engine works](docs/ga-engine.md).
