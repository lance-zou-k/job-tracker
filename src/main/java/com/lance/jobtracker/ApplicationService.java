// Business logic for job applications (Create, Read, Update, Delete).
// Every method works on the logged-in user's own applications only.
package com.lance.jobtracker;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class ApplicationService {
    private final ApplicationRepository applicationRepository;
    private final UserRepository userRepository;

    public ApplicationService(ApplicationRepository applicationRepository, UserRepository userRepository) {
        this.applicationRepository = applicationRepository;
        this.userRepository = userRepository;
    }

    // The JwtFilter puts the email from the token into the security context.
    private User getCurrentUser() {
        String email = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByEmail(email).orElseThrow();
    }

    public Application createApplication(Application application) {
        application.setId(null); // let the database assign the id
        application.setUser(getCurrentUser());
        return applicationRepository.save(application);
    }

    // Empty if the id doesn't exist OR belongs to someone else. The controller
    // returns 404 in both cases, so other users' ids aren't revealed.
    public Optional<Application> readApplication(Long id) {
        return applicationRepository.findByIdAndUser(id, getCurrentUser());
    }

    @Transactional
    public Optional<Application> updateApplication(Long id, Application updated) {
        return readApplication(id).map(existing -> {
            existing.setCompanyName(updated.getCompanyName());
            existing.setRole(updated.getRole());
            existing.setStatus(updated.getStatus());
            existing.setDateApplied(updated.getDateApplied());
            existing.setNotes(updated.getNotes());
            existing.setContactName(updated.getContactName());
            return applicationRepository.save(existing);
        });
    }

    @Transactional
    public boolean deleteApplication(Long id) {
        Optional<Application> existing = readApplication(id);
        existing.ifPresent(applicationRepository::delete);
        return existing.isPresent();
    }

    // All of the current user's applications, for the dashboard and table.
    public List<Application> getAllApplications() {
        return applicationRepository.findByUser(getCurrentUser());
    }
}
