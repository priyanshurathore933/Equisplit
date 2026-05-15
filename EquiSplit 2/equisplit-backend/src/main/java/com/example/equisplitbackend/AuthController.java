package com.example.equisplitbackend;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
public class AuthController {

    @Autowired
    private UserRepository userRepository;

    // REGISTER
    @PostMapping("/register")
    public String register(@RequestBody User user) {

    Optional<User> existing = userRepository.findByUsername(user.getUsername());

    if (existing.isPresent()) {
        return "ERROR: Username already exists";
    }

    userRepository.save(user);
    return "User registered successfully";
}
    // LOGIN
    @PostMapping("/login")
    public String login(@RequestBody User user, HttpSession session) {

    Optional<User> existing = userRepository.findByUsername(user.getUsername());

    if (existing.isEmpty()) {
        return "ERROR: User not found";
    }

    if (!existing.get().getPassword().equals(user.getPassword())) {
        return "ERROR: Wrong password";
    }

    session.setAttribute("username", existing.get().getUsername());
    return "SUCCESS";
}

    @PostMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "LOGGED_OUT";
    }

    @GetMapping("/session")
    public String sessionUser(HttpSession session) {
        Object username = session.getAttribute("username");
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "No active session");
        }
        return username.toString();
    }

    @GetMapping("/test-register")
    public String testRegister() {
    User user = new User();
    user.setUsername("testuser");
    user.setPassword("1234");

    userRepository.save(user);
    return "User added from browser";
}
}
