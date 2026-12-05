package com.wedding.platform.content.collection.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

/** 作品集创作者ID实体。 */
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class CollectionCreatorId implements Serializable {

    @Column(name = "collection_id")
    private Long collectionId;

    @Column(name = "creator_user_id")
    private Long creatorUserId;
}
