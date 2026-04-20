package com.example.demo.domain;

import com.example.demo.enums.RoleEnum;
import lombok.*;

import java.util.Set;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
@EqualsAndHashCode
public class TableNode {
    private String name;
    private String schema;
    private Set<RoleEnum> roles;
}
