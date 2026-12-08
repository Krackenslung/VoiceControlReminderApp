import pandas as pd
from sklearn.metrics import cohen_kappa_score, confusion_matrix
import argparse
import sys

def severity_to_num(sev):
    mapping = {'BAJA': 1, 'MEDIA': 2, 'ALTA': 3, 'CRITICA': 4}
    return mapping.get(sev, -1)

def main():
    parser = argparse.ArgumentParser(description='Calculate Cohen Kappa for Avisame AI evaluation.')
    parser.add_argument('--reminders', required=True, help='Path to avisame_recordatorios.csv')
    args = parser.parse_args()

    try:
        df = pd.read_csv(args.reminders)
    except Exception as e:
        print(f"Error reading CSV: {e}")
        sys.exit(1)

    # Filter where ai_severity is present and valid
    valid_df = df[df['ai_severity'].notna() & df['final_severity'].notna()].copy()
    if len(valid_df) == 0:
        print("No valid paired records found.")
        sys.exit(0)

    # Map to numeric
    valid_df['ai_num'] = valid_df['ai_severity'].apply(severity_to_num)
    valid_df['user_num'] = valid_df['final_severity'].apply(severity_to_num)

    # Filter invalid parsing
    valid_df = valid_df[(valid_df['ai_num'] != -1) & (valid_df['user_num'] != -1)]

    if len(valid_df) == 0:
        print("No valid numeric paired records found.")
        sys.exit(0)

    y_true = valid_df['user_num']
    y_pred = valid_df['ai_num']

    kappa_linear = cohen_kappa_score(y_true, y_pred, weights='linear')
    kappa_quad = cohen_kappa_score(y_true, y_pred, weights='quadratic')

    print(f"Total evaluated: {len(valid_df)}")
    print(f"Cohen Kappa (linear weights): {kappa_linear:.4f}")
    print(f"Cohen Kappa (quadratic weights): {kappa_quad:.4f}")

    print("\nConfusion Matrix (Rows: User, Cols: AI)")
    print("Labels: 1=Baja, 2=Media, 3=Alta, 4=Critica")
    cm = confusion_matrix(y_true, y_pred, labels=[1, 2, 3, 4])
    print(pd.DataFrame(cm, index=[1, 2, 3, 4], columns=[1, 2, 3, 4]))

if __name__ == '__main__':
    main()
