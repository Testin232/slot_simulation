# Scripts in this project

## Run simulator
```bash
.\scripts\run-sim.ps1 -Spins 10000 -Seed 12345 -PassThru
```


## Run Dependency Visualization
```bash
# Flowchart Code Dependency Visualization horizontal
python scripts/generate_dependency_dot.py --dark --rankdir LR --dpi 400

# Flowchart Code Dependency Visualization vertical
python scripts/generate_dependency_dot.py --dark --rankdir TB --dpi 400
```
