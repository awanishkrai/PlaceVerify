'use client';

import React, { useEffect, useState } from 'react';
import { useParams, useRouter } from 'next/navigation';
import Link from 'next/link';
import { useAuth } from '@/lib/auth-context';
import { fetchPostDetail, verifyPost, markScam, patchPost, Post, ExtractedDetails } from '@/lib/api';
import { PostDetailCard } from '@/components/PostDetailCard';

export default function QueueDetailPage() {
  const params = useParams();
  const router = useRouter();
  const { idToken } = useAuth();
  const postId = params.id as string;

  const [post, setPost] = useState<Post | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    if (!idToken || !postId) return;
    fetchPostDetail(idToken, postId)
      .then((data) => setPost(data))
      .catch((err) => alert((err as Error).message))
      .finally(() => setLoading(false));
  }, [idToken, postId]);

  async function handleVerify(id: string, note?: string) {
    if (!idToken) return;
    const updated = await verifyPost(idToken, id, note);
    setPost(updated);
    alert('Post officially verified!');
    router.push('/dashboard/queue');
  }

  async function handleMarkScam(id: string, note?: string) {
    if (!idToken) return;
    const updated = await markScam(idToken, id, note);
    setPost(updated);
    alert('Post marked as confirmed scam!');
    router.push('/dashboard/queue');
  }

  async function handleEdit(id: string, fields: Partial<ExtractedDetails>) {
    if (!idToken) return;
    const updated = await patchPost(idToken, id, fields);
    setPost(updated);
    alert('Extracted details updated!');
  }

  if (loading) {
    return <div className="p-8 text-center text-slate-500">Loading post details...</div>;
  }

  if (!post) {
    return <div className="p-8 text-center text-rose-500">Post not found.</div>;
  }

  return (
    <div className="space-y-6">
      <div className="flex items-center gap-3">
        <Link
          href="/dashboard/queue"
          className="text-xs font-semibold text-slate-400 hover:text-white"
        >
          ← Back to Queue
        </Link>
      </div>

      <PostDetailCard
        post={post}
        onVerify={handleVerify}
        onMarkScam={handleMarkScam}
        onEdit={handleEdit}
      />
    </div>
  );
}

