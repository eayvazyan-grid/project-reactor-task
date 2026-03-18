package com.griddynamics.reactive.course.orderaggregationservice.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

/**
 * MongoDB document stored in the {@code users} collection.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "users")
public class UserInfo {

    @Id
    private String id;

    @Indexed(unique = true)
    private String userId;

    private String userName;
    private String phoneNumber;
}
