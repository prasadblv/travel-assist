{{- define "travel-assistant.name" -}}
{{- default .Chart.Name .Values.nameOverride | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "travel-assistant.fullname" -}}
{{- printf "%s-%s" .Release.Name (include "travel-assistant.name" .) | trunc 63 | trimSuffix "-" -}}
{{- end -}}

{{- define "travel-assistant.labels" -}}
app.kubernetes.io/name: {{ include "travel-assistant.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
app.kubernetes.io/version: {{ .Chart.AppVersion | quote }}
app.kubernetes.io/managed-by: {{ .Release.Service }}
helm.sh/chart: {{ printf "%s-%s" .Chart.Name .Chart.Version | replace "+" "_" }}
{{- end -}}

{{- define "travel-assistant.selectorLabels" -}}
app.kubernetes.io/name: {{ include "travel-assistant.name" . }}
app.kubernetes.io/instance: {{ .Release.Name }}
{{- end -}}

{{- define "travel-assistant.appSelectorLabels" -}}
{{ include "travel-assistant.selectorLabels" . }}
app.kubernetes.io/component: app
{{- end -}}

{{- define "travel-assistant.secretName" -}}
{{- if .Values.app.existingSecret -}}
{{- .Values.app.existingSecret -}}
{{- else -}}
{{- printf "%s-secrets" (include "travel-assistant.fullname" .) -}}
{{- end -}}
{{- end -}}

{{- define "travel-assistant.postgresHost" -}}
{{- if .Values.postgresql.enabled -}}
{{- printf "%s-postgresql" (include "travel-assistant.fullname" .) -}}
{{- else -}}
{{- required "postgresql.externalHost is required when postgresql.enabled is false" .Values.postgresql.externalHost -}}
{{- end -}}
{{- end -}}

{{- define "travel-assistant.qdrantHost" -}}
{{- if .Values.qdrant.enabled -}}
{{- printf "%s-qdrant" (include "travel-assistant.fullname" .) -}}
{{- else -}}
{{- required "qdrant.externalHost is required when qdrant.enabled is false" .Values.qdrant.externalHost -}}
{{- end -}}
{{- end -}}
