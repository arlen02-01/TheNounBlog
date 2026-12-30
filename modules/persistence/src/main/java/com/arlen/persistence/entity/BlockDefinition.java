package com.arlen.persistence.entity;

import com.arlen.persistence.enums.DesignBlockType;
import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.Map;

@Entity
@Immutable
@Getter
@Table(name = "block_definitions")
public class BlockDefinition {
    @Id
    @Column(name = "block_definition_id")
    private Long id;
    private String code;
    private int version;
    @Enumerated(EnumType.STRING)
    @Column(name = "renderer_type")
    private DesignBlockType rendererType;
    private String name;
    private String category;
    private String description;
    private String icon;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "default_layout")
    private Map<String, Object> defaultLayout;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "default_props")
    private Map<String, Object> defaultProps;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "props_schema")
    private Map<String, Object> propsSchema;
    @Column(name = "allow_children")
    private boolean allowChildren;
    @Column(name = "is_active")
    private boolean active;
    @Column(name = "sort_order")
    private int sortOrder;
    private Instant createdAt;
    private Instant updatedAt;
}
