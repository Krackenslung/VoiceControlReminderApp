# Analysis

This directory contains the Python script to analyze the level of agreement between the AI's predicted severity and the user's final chosen severity.

## Requirements
```bash
pip install pandas scikit-learn
```

## Usage
Once you manually export the data to the Documents folder using `CsvExporter` and transfer `avisame_recordatorios.csv` to your computer, run:

```bash
python kappa.py --reminders avisame_recordatorios.csv
```

It will output the linear weighted kappa, quadratic weighted kappa, and the confusion matrix.
