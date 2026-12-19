package com.socialmedia.business.service;

import com.socialmedia.common.exception.BusinessException;
import com.socialmedia.common.exception.ErrorCode;
import com.socialmedia.common.security.AuthenticatedUser;
import com.socialmedia.data.repository.CommentRepository;
import com.socialmedia.data.repository.PostRepository;
import com.socialmedia.presentation.dto.request.CommentRequest;
import com.socialmedia.presentation.dto.response.CommentIdResponse;
import com.socialmedia.presentation.dto.response.CommentResponse;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CommentService {
    private final CommentRepository comments;
    private final PostRepository posts;

    public CommentService(CommentRepository comments, PostRepository posts) {
        this.comments = comments;
        this.posts = posts;
    }

    public CommentIdResponse create(long postId, AuthenticatedUser author, CommentRequest request) {
        requirePost(postId);
        var id = comments.create(author.userId(), postId, request.content());
        if (id.isEmpty()) {
            // A post can disappear between the existence check and the insert.
            requirePost(postId);
            throw new BusinessException(ErrorCode.CONFLICT);
        }
        return new CommentIdResponse(id.getAsLong());
    }

    public List<CommentResponse> findByPostId(long postId) {
        var rows = comments.findByPostId(postId);
        // The FK guarantees a parent for nonempty results. Distinguish [] from a deleted post.
        if (rows.isEmpty()) requirePost(postId);
        return rows.stream().map(CommentResponse::from).toList();
    }

    private void requirePost(long postId) {
        if (posts.findById(postId).isEmpty()) throw new BusinessException(ErrorCode.NOT_FOUND);
    }
}
