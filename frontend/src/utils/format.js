const dateTime = new Intl.DateTimeFormat('zh-TW', {
  month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit', hour12: false,
})

export const formatTime = instant => dateTime.format(new Date(instant))
export const initial = name => Array.from(name.trim())[0] || '日'
