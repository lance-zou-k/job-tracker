//Repository is an interface handles database communication.
package com.lance.jobtracker;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long> {
    List<Application> findByUser(User user);

    // Only returns the application if it belongs to this user, so one user
    // can never read, edit or delete another user's data by guessing an id.
    Optional<Application> findByIdAndUser(Long id, User user);
}
