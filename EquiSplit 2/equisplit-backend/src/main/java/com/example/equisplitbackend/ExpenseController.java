package com.example.equisplitbackend;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.util.List;

@RestController
@RequestMapping("/api/expenses")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class ExpenseController {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private MLService mlService;

    @GetMapping("/{username}")
    public List<Expense> getUserExpenses(@PathVariable String username) {
    return expenseRepository.findByUsername(username);
}

    @GetMapping("/session")
    public List<Expense> getSessionExpenses(HttpSession session) {
        return expenseRepository.findByUsername(requireSessionUser(session));
    }

    @PostMapping
    public Expense addExpense(@RequestBody Expense expense) {
        return expenseRepository.save(expense);
    }

    @PostMapping("/session")
    public Expense addSessionExpense(@RequestBody Expense expense, HttpSession session) {
        expense.setUsername(requireSessionUser(session));
        return expenseRepository.save(expense);
    }

    @DeleteMapping("/{id}")
    public void deleteExpense(@PathVariable Integer id) {
        expenseRepository.deleteById(id);
    }

    @DeleteMapping("/session/{id}")
    public void deleteSessionExpense(@PathVariable Integer id, HttpSession session) {
        Expense expense = expenseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found"));

        if (!expense.getUsername().equals(requireSessionUser(session))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot delete another user's expense");
        }

        expenseRepository.delete(expense);
    }

    @GetMapping("/predict")
    public String predictNextExpense() {
        return mlService.predictNextExpense();
    }

    @GetMapping("/health")
    public String health() {
        return "UP";
    }

    @GetMapping("/")
public String home() {
    return "EquiSplit Backend Running";
}

    private String requireSessionUser(HttpSession session) {
        Object username = session.getAttribute("username");
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active session");
        }
        return username.toString();
    }
}
