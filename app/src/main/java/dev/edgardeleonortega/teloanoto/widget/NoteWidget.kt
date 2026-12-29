package dev.edgardeleonortega.teloanoto.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import dev.edgardeleonortega.teloanoto.MainActivity
import dev.edgardeleonortega.teloanoto.R
import dev.edgardeleonortega.teloanoto.TeLoAnotoApp
import dev.edgardeleonortega.teloanoto.domain.Note
import dev.edgardeleonortega.teloanoto.domain.NoteType
import dev.edgardeleonortega.teloanoto.domain.ShoppingList
import dev.edgardeleonortega.teloanoto.domain.TaskList
import dev.edgardeleonortega.teloanoto.domain.limitedTo
import dev.edgardeleonortega.teloanoto.i18n.AppLocale
import dev.edgardeleonortega.teloanoto.ui.common.formatDate
import dev.edgardeleonortega.teloanoto.ui.common.formatReminder
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * One note on the home screen, picked in [WidgetConfigActivity]. Lists can be checked off right
 * there. Protected notes never show up here, a widget can't ask for the PIN.
 */
class NoteWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val container = (context.applicationContext as TeLoAnotoApp).container
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        // Read once up front so the first frame isn't empty, then follow the live data.
        val initial = container.notes.notes.first()
        provideContent {
            val notes by remember { container.notes.notes }.collectAsState(initial)
            val chosen by container.widgets.chosen.collectAsState()
            val note = notes.firstOrNull { it.id == chosen[widgetId] && !it.type.isProtected }
            if (note != null) NoteView(note) else EmptyView(widgetId)
        }
    }

    companion object {
        val SMALL = DpSize(100.dp, 100.dp)
        val WIDE = DpSize(220.dp, 100.dp)
        val TALL = DpSize(220.dp, 200.dp)
    }
}

/** Same palette as the app. */
private object WidgetColors {
    val text = ColorProvider(day = Color(0xFF1B1B1F), night = Color(0xFFF1EFE6))
    val textSoft = ColorProvider(day = Color(0xFF5A5446), night = Color(0xFFA9AFC7))
    val overdue = ColorProvider(day = Color(0xFFA3262B), night = Color(0xFFFF9C9C))
    val progress = ColorProvider(day = Color(0xFF23793D), night = Color(0xFF3DB05C))
    val track = ColorProvider(day = Color(0xFFD4D4D8), night = Color(0xFF333A5E))
}

/** .9.png background per type, with a night version. The insets are the frame's thickness. */
private class Sheet(val image: Int, val icon: Int, val left: Dp, val top: Dp, val right: Dp, val bottom: Dp)

private fun sheetOf(type: NoteType): Sheet = when (type) {
    NoteType.SHOPPING -> Sheet(R.drawable.widget_sheet_shopping, R.drawable.widget_ic_shopping, 17.dp, 24.dp, 17.dp, 16.dp)
    NoteType.TASKS -> Sheet(R.drawable.widget_sheet_tasks, R.drawable.widget_ic_tasks, 17.dp, 27.dp, 17.dp, 14.dp)
    NoteType.REMINDER -> Sheet(R.drawable.widget_sheet_reminder, R.drawable.widget_ic_reminder, 17.dp, 24.dp, 17.dp, 29.dp)
    else -> Sheet(R.drawable.widget_sheet_note, R.drawable.widget_ic_note, 12.dp, 25.dp, 12.dp, 19.dp)
}

@Composable
private fun SheetBox(sheet: Sheet, content: @Composable () -> Unit) {
    // Our own small radius, or the launcher cuts the frame with a bigger one.
    Box(GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(4.dp)) {
        Image(ImageProvider(sheet.image), contentDescription = null, GlanceModifier.fillMaxSize(), ContentScale.FillBounds)
        Box(
            GlanceModifier.fillMaxSize()
                .padding(start = sheet.left, top = sheet.top, end = sheet.right, bottom = sheet.bottom),
        ) { content() }
    }
}

/** [index] is the line's place in the note, to find it again when tapped. */
private class CheckLine(val index: Int, val text: String, val done: Boolean, val due: LocalDate? = null)

/** Android caps how much a widget can send to the launcher. */
private const val MAX_LINES = 60
private const val MAX_LINE_TEXT = 120
private const val MAX_BODY = 1_500

@Composable
private fun NoteView(note: Note) {
    when (note.type) {
        NoteType.SHOPPING -> ChecklistView(
            note,
            remember(note.body) { ShoppingList.parse(note.body).map { CheckLine(it.id.toInt(), it.text, it.done) } },
        )
        NoteType.TASKS -> ChecklistView(
            note,
            remember(note.body) {
                TaskList.parse(note.body).sortedWith(TaskList.byDueDate).map { CheckLine(it.id.toInt(), it.text, it.done, it.due) }
            },
        )
        else -> TextNoteView(note)
    }
}

@Composable
private fun Header(note: Note, icon: Int, count: String? = null) {
    val context = appContext()
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(bottom = 4.dp).clickable(openNote(context, note.id)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(20.dp))
        Spacer(GlanceModifier.width(6.dp))
        Text(
            note.title.ifBlank { context.getString(R.string.untitled) },
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(color = WidgetColors.text, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
        if (count != null) Text(count, style = TextStyle(color = WidgetColors.textSoft, fontSize = 12.sp), maxLines = 1)
    }
}

@Composable
private fun ChecklistView(note: Note, lines: List<CheckLine>) {
    val context = appContext()
    val size = LocalSize.current
    val sheet = sheetOf(note.type)
    val done = lines.count { it.done }
    SheetBox(sheet) {
        Column(GlanceModifier.fillMaxSize()) {
            val count = context.getString(R.string.card_progress, done, lines.size)
            Header(note, sheet.icon, count.takeIf { lines.isNotEmpty() && size.width >= NoteWidget.WIDE.width })
            if (lines.isEmpty()) {
                Text(
                    context.getString(R.string.widget_empty_list),
                    modifier = GlanceModifier.fillMaxWidth().clickable(openNote(context, note.id)),
                    style = TextStyle(color = WidgetColors.textSoft, fontSize = 13.sp),
                )
                return@Column
            }
            if (size.height >= NoteWidget.TALL.height) {
                LinearProgressIndicator(
                    progress = done.toFloat() / lines.size,
                    modifier = GlanceModifier.fillMaxWidth().height(5.dp),
                    color = WidgetColors.progress,
                    backgroundColor = WidgetColors.track,
                )
                Spacer(GlanceModifier.height(4.dp))
            }
            // Pending first.
            val shown = lines.sortedBy { it.done }.take(MAX_LINES)
            LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
                items(shown, itemId = { it.index.toLong() }) { line -> CheckRow(note.id, line) }
                if (lines.size > shown.size) {
                    item {
                        Text(
                            context.getString(R.string.card_more_items, lines.size - shown.size),
                            modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp).clickable(openNote(context, note.id)),
                            style = TextStyle(color = WidgetColors.textSoft, fontSize = 12.sp),
                        )
                    }
                }
            }
        }
    }
}

/** The whole row is tappable, the box alone is hard to hit. */
@Composable
private fun CheckRow(noteId: String, line: CheckLine) {
    val context = appContext()
    Row(
        modifier = GlanceModifier.fillMaxWidth().padding(vertical = 5.dp).clickable(
            actionRunCallback<CheckAction>(
                actionParametersOf(
                    CheckAction.NoteId to noteId,
                    CheckAction.Index to line.index,
                    CheckAction.Line to line.text,
                    CheckAction.Done to !line.done,
                ),
            ),
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            ImageProvider(if (line.done) R.drawable.widget_ic_check_on else R.drawable.widget_ic_check_off),
            contentDescription = context.getString(if (line.done) R.string.shopping_unmark else R.string.widget_mark),
            modifier = GlanceModifier.size(20.dp),
        )
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.defaultWeight()) {
            Text(
                line.text.limitedTo(MAX_LINE_TEXT),
                style = TextStyle(
                    color = if (line.done) WidgetColors.textSoft else WidgetColors.text,
                    fontSize = 14.sp,
                    textDecoration = if (line.done) TextDecoration.LineThrough else TextDecoration.None,
                ),
                maxLines = 2,
            )
            if (line.due != null && !line.done) {
                // Always the date, never "today". The widget may not redraw at midnight.
                Text(
                    formatDate(context, line.due),
                    style = TextStyle(
                        color = if (line.due < LocalDate.now()) WidgetColors.overdue else WidgetColors.textSoft,
                        fontSize = 12.sp,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

/** Reminders and free notes. */
@Composable
private fun TextNoteView(note: Note) {
    val context = appContext()
    val sheet = sheetOf(note.type)
    val open = openNote(context, note.id)
    SheetBox(sheet) {
        Column(GlanceModifier.fillMaxSize()) {
            Header(note, sheet.icon)
            LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
                item {
                    Column(GlanceModifier.fillMaxWidth().clickable(open)) {
                        if (note.remindAt != null) {
                            Text(
                                formatReminder(context, note.remindAt),
                                style = TextStyle(color = WidgetColors.textSoft, fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            )
                            Spacer(GlanceModifier.height(4.dp))
                        }
                        val body = note.body.trim()
                        Text(
                            when {
                                body.isEmpty() -> context.getString(R.string.card_empty)
                                body.length > MAX_BODY -> body.limitedTo(MAX_BODY) + "…"
                                else -> body
                            },
                            style = TextStyle(color = if (body.isEmpty()) WidgetColors.textSoft else WidgetColors.text, fontSize = 14.sp),
                        )
                    }
                }
            }
        }
    }
}

/** No note picked yet, or it was deleted. */
@Composable
private fun EmptyView(widgetId: Int) {
    val context = appContext()
    val sheet = sheetOf(NoteType.NOTE)
    SheetBox(sheet) {
        Column(
            modifier = GlanceModifier.fillMaxSize().clickable(chooseNote(context, widgetId)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(ImageProvider(sheet.icon), contentDescription = null, modifier = GlanceModifier.size(32.dp))
            Spacer(GlanceModifier.height(6.dp))
            Text(
                context.getString(R.string.widget_choose),
                style = TextStyle(color = WidgetColors.text, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                maxLines = 2,
            )
        }
    }
}

/** In the app's language, which can differ from the phone's. */
@Composable
private fun appContext(): Context = AppLocale.wrap(LocalContext.current)

private fun openNote(context: Context, noteId: String): Action = actionStartActivity(
    // The data makes each note's PendingIntent different, extras don't count.
    MainActivity.openNoteIntent(context, noteId).setData(Uri.fromParts("note", noteId, null)),
)

private fun chooseNote(context: Context, widgetId: Int): Action = actionStartActivity(
    Intent(context, WidgetConfigActivity::class.java)
        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        .setData(Uri.fromParts("widget", widgetId.toString(), null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
)

/** Checks a line off without opening the app. */
class CheckAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val container = (context.applicationContext as TeLoAnotoApp).container
        container.notes.setDone(
            id = parameters[NoteId] ?: return,
            index = parameters[Index] ?: return,
            text = parameters[Line] ?: return,
            done = parameters[Done] ?: return,
        )
        NoteWidget().update(context, glanceId)
    }

    companion object {
        val NoteId = ActionParameters.Key<String>("note")
        val Index = ActionParameters.Key<Int>("index")
        val Line = ActionParameters.Key<String>("line")
        val Done = ActionParameters.Key<Boolean>("done")
    }
}
