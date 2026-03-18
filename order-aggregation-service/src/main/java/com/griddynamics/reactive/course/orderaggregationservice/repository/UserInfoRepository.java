package com.griddynamics.reactive.course.orderaggregationservice.repository;

import com.griddynamics.reactive.course.orderaggregationservice.domain.UserInfo;
import org.springframework.data.mongodb.repository.ReactiveMongoRepository;
import reactor.core.publisher.Mono;

/**
 * Reactive Spring Data repository for {@link UserInfo} documents.
 * All methods return non-blocking {@link reactor.core.publisher.Mono} /
 * {@link reactor.core.publisher.Flux} types.
 */
public interface UserInfoRepository extends ReactiveMongoRepository<UserInfo, String> {
    Mono<UserInfo> findByUserId(String userId);
}
