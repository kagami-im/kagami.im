package im.kagami.post.domain;

import lombok.Data;

@Data
public class TagCountRow {

    private Long tagId;
    private String name;
    private long postCount;
}
