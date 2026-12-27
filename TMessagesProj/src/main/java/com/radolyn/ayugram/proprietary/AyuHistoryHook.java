package com.radolyn.ayugram.proprietary;

import android.util.Pair;
import android.util.SparseArray;
import com.radolyn.ayugram.AyuConfig;
import com.radolyn.ayugram.database.AyuData;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashSet;

public final class AyuHistoryHook {
    private AyuHistoryHook() {}

    public static Pair<Integer, Integer> getMinAndMaxIds(ArrayList<MessageObject> page) {
        if (page.isEmpty()) return Pair.create(0, 0);
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
        for (var item : page) {
            low = Math.min(low, item.getId());
            high = Math.max(high, item.getId());
        }
        return Pair.create(low, high);
    }

    public static void doHook(int account, ArrayList<MessageObject> page,
                              SparseArray<MessageObject>[] loaded, int start, int end,
                              long dialog, int limit, long topic, boolean secret) {
        if (secret || limit <= 0 || !AyuConfig.saveDeletedMessageFor(account, dialog)) return;
        long user = UserConfig.getInstance(account).getClientUserId();
        if (user == 0) return;
        var rows = AyuData.getDeletedMessageDao().getMessages(user, dialog, topic,
                Math.min(start, end), Math.max(start, end), Math.min(limit, 500));
        if (rows.isEmpty()) return;
        var seen = new HashSet<Integer>();
        for (var item : page) seen.add(item.getId());
        boolean ascending = page.size() > 1 && page.get(0).getId() < page.get(page.size() - 1).getId();
        for (var entry : rows) {
            var row = entry.message;
            if (row == null || row.userId != user || row.dialogId != dialog || row.topicId != topic
                    || row.messageId <= 0 || loaded[0].get(row.messageId) != null || !seen.add(row.messageId)) continue;
            var m = new TLRPC.TL_message();
            AyuMessageUtils.map(row, m, account);
            AyuMessageUtils.mapMedia(row, m);
            m.ayuDeleted = true;
            m.unread = false;
            if (entry.reactions != null && !entry.reactions.isEmpty()) {
                m.reactions = new TLRPC.TL_messageReactions();
                for (var saved : entry.reactions) {
                    var count = new TLRPC.TL_reactionCount();
                    count.count = saved.count;
                    count.chosen = saved.selfSelected;
                    if (saved.isCustom) {
                        var custom = new TLRPC.TL_reactionCustomEmoji();
                        custom.document_id = saved.documentId;
                        count.reaction = custom;
                    } else {
                        var emoji = new TLRPC.TL_reactionEmoji();
                        emoji.emoticon = saved.emoticon;
                        count.reaction = emoji;
                    }
                    m.reactions.results.add(count);
                }
                m.flags |= 1 << 20;
            }
            int i = 0;
            while (i < page.size()) {
                int id = page.get(i).getId();
                if (id > 0 && (ascending ? id > m.id : id < m.id)) break;
                i++;
            }
            page.add(i, new MessageObject(account, m, false, true));
        }
    }
}
