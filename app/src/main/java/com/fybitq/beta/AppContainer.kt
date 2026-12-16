package com.fybitq.beta

import android.content.Context
import com.fybitq.beta.data.BroadcastWidgetSync
import com.fybitq.beta.data.FybitQDbHelper
import com.fybitq.beta.data.FybitQRepository
import com.fybitq.beta.data.LocalFybitQRepository
import com.fybitq.beta.data.WidgetSync
import com.fybitq.beta.domain.DateProvider
import com.fybitq.beta.domain.SystemDateProvider

class AppContainer(
    context: Context,
    val dateProvider: DateProvider = SystemDateProvider(),
    val widgetSync: WidgetSync = BroadcastWidgetSync(context)
) {
    private val appContext = context.applicationContext

    val dbHelper: FybitQDbHelper = FybitQDbHelper(appContext)
    val repository: FybitQRepository = LocalFybitQRepository(
        dbHelper = dbHelper,
        dateProvider = dateProvider,
        widgetSync = widgetSync
    )
}
