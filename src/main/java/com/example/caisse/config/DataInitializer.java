package com.example.caisse.config;

import com.example.caisse.models.ERole;
import com.example.caisse.models.Role;
import com.example.caisse.models.User;
import com.example.caisse.repository.RoleRepository;
import com.example.caisse.repository.UserRepository;
import com.example.caisse.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

// Runs once each time the application starts: creates the 3 roles and the first admin if they are missing
@Component
public class DataInitializer implements CommandLineRunner {

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserService userService;

    @Value("${caisse.app.adminUsername}")
    private String adminUsername;

    @Value("${caisse.app.adminEmail}")
    private String adminEmail;

    @Value("${caisse.app.adminPassword}")
    private String adminPassword;

    @Override
    public void run(String... args) {
        for (ERole name : ERole.values()) {
            if (roleRepository.findByName(name).isEmpty()) {
                Role role = new Role();
                role.setName(name);
                roleRepository.save(role);
            }
        }

        // Only an admin can create users, so the application must create the first admin
        if (!userRepository.existsByRolesName(ERole.ROLE_ADMIN)) {
            Role role = new Role();
            role.setName(ERole.ROLE_ADMIN);
            User admin = new User();
            admin.setUsername(adminUsername);
            admin.setEmail(adminEmail);
            admin.setPassword(adminPassword);
            admin.getRoles().add(role);
            userService.create(admin);
        }
    }
}
