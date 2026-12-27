package com.radolyn.ayugram.proprietary;

import com.radolyn.ayugram.AyuConfig;
import com.radolyn.ayugram.AyuConstants;
import com.radolyn.ayugram.database.entities.AyuMessageBase;
import com.radolyn.ayugram.messages.AyuSavePreferences;
import org.telegram.messenger.*;
import org.telegram.tgnet.SerializedData;
import org.telegram.tgnet.TLRPC;
import java.io.*;
import java.util.UUID;

/** Local history adapter for IvunemiTalk. */
public final class AyuMessageUtils {
    private AyuMessageUtils() {}

    public static void map(AyuSavePreferences p, AyuMessageBase row) {
        var m = p.getMessage();
        row.userId = p.getUserId();
        row.dialogId = p.getDialogId();
        row.topicId = p.getTopicId();
        row.messageId = p.getMessageId();
        row.entityCreateDate = p.getRequestCatchTime();
        row.date = m.date;
        row.editDate = m.edit_date;
        row.groupedId = m.grouped_id;
        row.flags = m.flags;
        row.views = m.views;
        row.fromId = MessageObject.getPeerId(m.from_id);
        row.peerId = MessageObject.getPeerId(m.peer_id);
        row.text = m.message == null ? "" : m.message;
        if (m.reply_to != null) {
            row.replyFlags = m.reply_to.flags;
            row.replyMessageId = m.reply_to.reply_to_msg_id;
            row.replyTopId = m.reply_to.reply_to_top_id;
            row.replyPeerId = MessageObject.getPeerId(m.reply_to.reply_to_peer_id);
            row.replyForumTopic = m.reply_to.forum_topic;
        }
        if (m.fwd_from != null) {
            row.fwdFlags = m.fwd_from.flags;
            row.fwdFromId = MessageObject.getPeerId(m.fwd_from.from_id);
            row.fwdName = m.fwd_from.from_name;
            row.fwdDate = m.fwd_from.date;
            row.fwdPostAuthor = m.fwd_from.post_author;
        }
        if (AyuConfig.saveFormatting && m.entities != null && !m.entities.isEmpty()) {
            var data = new SerializedData();
            try {
                data.writeInt32(m.entities.size());
                for (var entity : m.entities) entity.serializeToStream(data);
                row.textEntities = data.toByteArray();
            } finally { data.cleanup(); }
        }
    }

    public static void map(AyuMessageBase row, TLRPC.Message m, int account) {
        var controller = MessagesController.getInstance(account);
        m.dialog_id = row.dialogId;
        m.peer_id = controller.getPeer(row.peerId == 0 ? row.dialogId : row.peerId);
        if (row.fromId != 0) m.from_id = controller.getPeer(row.fromId);
        m.id = row.messageId;
        m.date = row.date;
        m.edit_date = row.editDate;
        m.grouped_id = row.groupedId;
        m.views = row.views;
        m.out = (row.flags & 2) != 0;
        m.post = (row.flags & 16384) != 0;
        m.message = row.text == null ? "" : row.text;
        m.flags = row.flags & (2 | 256 | 1024 | 16384 | 32768 | 131072);
        if (row.replyMessageId != 0) {
            m.reply_to = new TLRPC.TL_messageReplyHeader();
            m.reply_to.flags = row.replyFlags;
            m.reply_to.reply_to_msg_id = row.replyMessageId;
            m.reply_to.reply_to_top_id = row.replyTopId;
            m.reply_to.forum_topic = row.replyForumTopic;
            if (row.replyPeerId != 0) m.reply_to.reply_to_peer_id = controller.getPeer(row.replyPeerId);
            m.flags |= 8;
        }
        if (row.fwdDate != 0) {
            m.fwd_from = new TLRPC.TL_messageFwdHeader();
            m.fwd_from.flags = row.fwdFlags & (1 | 8 | 32);
            m.fwd_from.date = row.fwdDate;
            m.fwd_from.from_name = row.fwdName;
            m.fwd_from.post_author = row.fwdPostAuthor;
            if (row.fwdFromId != 0) m.fwd_from.from_id = controller.getPeer(row.fwdFromId);
            m.flags |= 4;
        }
        if (row.textEntities != null) {
            var data = new SerializedData(row.textEntities);
            try {
                int count = data.readInt32(true);
                if (count < 0 || count > 4096) return;
                for (int i = 0; i < count; i++)
                    m.entities.add(TLRPC.MessageEntity.TLdeserialize(data, data.readInt32(true), true));
                if (!m.entities.isEmpty()) m.flags |= 128;
            } catch (RuntimeException invalid) { m.entities.clear(); }
            finally { data.cleanup(); }
        }
    }

    private static boolean saveMedia(AyuSavePreferences p) {
        long id = p.getDialogId();
        if (!AyuConfig.saveMedia || DialogObject.isEncryptedDialog(id)) return false;
        if (id > 0) return AyuConfig.saveMediaInPrivateChats;
        var chat = MessagesController.getInstance(p.getAccountId()).getChat(-id);
        if (chat == null) return false;
        if (ChatObject.isChannelAndNotMegaGroup(chat))
            return ChatObject.isPublic(chat) ? AyuConfig.saveMediaInPublicChannels : AyuConfig.saveMediaInPrivateChannels;
        return ChatObject.isPublic(chat) ? AyuConfig.saveMediaInPublicGroups : AyuConfig.saveMediaInPrivateGroups;
    }

    public static void mapMedia(AyuSavePreferences p, AyuMessageBase row, boolean copy) {
        var m = p.getMessage();
        if (m.media == null || m.media.ttl_seconds != 0 || m.ttl_period != 0 || !saveMedia(p)) return;
        if (m.media instanceof TLRPC.TL_messageMediaPhoto && m.media.photo != null) {
            row.documentType = AyuConstants.DOCUMENT_TYPE_PHOTO;
        } else if (m.media instanceof TLRPC.TL_messageMediaDocument && m.media.document != null) {
            row.documentType = MessageObject.isStickerDocument(m.media.document)
                    ? AyuConstants.DOCUMENT_TYPE_STICKER : AyuConstants.DOCUMENT_TYPE_FILE;
            row.mimeType = m.media.document.mime_type;
        } else return;
        var data = new SerializedData();
        try {
            m.media.serializeToStream(data);
            row.documentSerialized = data.toByteArray();
        } finally { data.cleanup(); }
        File source = FileLoader.getInstance(p.getAccountId()).getPathToMessage(m);
        if (source == null || !source.isFile()) return;
        if (!copy) {
            row.mediaPath = source.getAbsolutePath();
            return;
        }
        File dir = new File(ApplicationLoader.applicationContext.getFilesDir(), "Saved Attachments/" + row.userId);
        if (!dir.mkdirs() && !dir.isDirectory()) return;
        File target = new File(dir, UUID.randomUUID() + "_" + source.getName());
        try (var input = new FileInputStream(source); var output = new FileOutputStream(target)) {
            byte[] buffer = new byte[65536];
            for (int n; (n = input.read(buffer)) != -1;) output.write(buffer, 0, n);
        } catch (IOException e) {
            target.delete();
            return;
        }
        row.mediaPath = target.getAbsolutePath();
    }

    public static void mapMedia(AyuMessageBase row, TLRPC.Message m) {
        if (row.documentSerialized == null) return;
        var data = new SerializedData(row.documentSerialized);
        try {
            m.media = TLRPC.MessageMedia.TLdeserialize(data, data.readInt32(true), true);
            m.flags |= 512;
            if (row.mediaPath != null && new File(row.mediaPath).isFile()) m.attachPath = row.mediaPath;
        } catch (RuntimeException invalid) { m.media = null; }
        finally { data.cleanup(); }
    }
}
