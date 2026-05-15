package com.example.equisplitbackend;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import smile.regression.OLS;
import smile.data.DataFrame;
import smile.data.formula.Formula;
import smile.data.vector.DoubleVector;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class MLService {

    @Autowired
    private ExpenseRepository expenseRepository;

    public String predictNextExpense() {

        List<Integer> amounts = new ArrayList<>();
        for (Expense e : expenseRepository.findAll()) {
            amounts.add(e.getAmount());
        }

        int n = amounts.size();

        if (n == 0) return "No expenses recorded yet.";
        if (n < 5) {
            int sum = amounts.stream().mapToInt(Integer::intValue).sum();
            return "Predicted next expense: Rs." + (sum / n) + " (add more expenses for full ML)";
        }

        double sumX = 0, sumY = 0, sumXY = 0, sumX2 = 0;

        for (int i = 0; i < n; i++) {
            double x = i;
            double y = amounts.get(i);
            sumX  += x;
            sumY  += y;
            sumXY += x * y;
            sumX2 += x * x;
        }

        double meanX = sumX / n;
        double meanY = sumY / n;

        double denom = (n * sumX2) - (sumX * sumX);
        double b, a;

        if (denom == 0) {
            return "Predicted next expense: Rs." + (int) meanY + " (mean prediction)";
        }

        b = ((n * sumXY) - (sumX * sumY)) / denom;
        a = meanY - (b * meanX);

        double prediction = a + b * n;
        prediction = Math.max(prediction, 1.0);
        
        double ssTot = 0, ssRes = 0;
        for (int i = 0; i < n; i++) {
            double y    = amounts.get(i);
            double yHat = a + b * i;
            ssTot += (y - meanY) * (y - meanY);
            ssRes += (y - yHat)  * (y - yHat);
        }
        double r2 = (ssTot == 0) ? 1.0 : 1.0 - (ssRes / ssTot);

        return String.format(
                "Predicted next expense: Rs.%.0f  (Linear Regression  R2=%.2f)",
                prediction, r2
        );
    }
}