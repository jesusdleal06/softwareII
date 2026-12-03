# AgendaPro en AWS EC2 (Ohio)

**No crear el stack hasta confirmar que la cuenta está en Free plan.** AWS
[convierte el plan a Paid al unirse a AWS Organizations](https://docs.aws.amazon.com/awsaccountbilling/latest/aboutv2/free-tier-plans.html).
La cuenta evaluada aparece asociada a una organización. Verifica el plan actual
y el crédito restante en Billing and Cost Management: si el plan dice Paid o
el operador no puede comprobarlo, no despliegues. Tener créditos o ver
`FreeTierEligible` en EC2 no demuestra que la cuenta esté en Free plan. No
actualices al plan de pago.

## Preparar y crear el stack

1. En Billing and Cost Management → Budgets → Create budget, usa la plantilla
   [Zero spend budget](https://docs.aws.amazon.com/cost-management/latest/userguide/budget-templates.html)
   con un correo del equipo y habilita las alertas de Free Tier. Una alerta no
   bloquea recursos ni garantiza cero cargos.
2. Confirma que existen el perfil CLI y el par de claves `agendapro` en
   `us-east-2`. Usa tu IPv4 pública con máscara `/32` para SSH; si tu proveedor cambia la IP de salida en cada conexión, usa el bloque `/24` que la contiene (la plantilla acepta de `/24` a `/32`).
3. Desde la raíz del repositorio, busca la última AMI compatible publicada por
   [Canonical](https://ubuntu.com/aws/docs/aws-how-to/instances/find-ubuntu-images/).
   La AMI es regional y se pasa por `ImageId`, sin depender de permisos SSM.

```bash
IMAGE_ID="$(aws ec2 describe-images --profile agendapro --region us-east-2 \
  --owners 099720109477 \
  --filters 'Name=name,Values=ubuntu/images/hvm-ssd-gp3/ubuntu-noble-24.04-arm64-server-*' \
            'Name=architecture,Values=arm64' 'Name=state,Values=available' \
  --query 'sort_by(Images,&CreationDate)[-1].ImageId' --output text)"
```

Revisa que `IMAGE_ID` sea una AMI válida de Ubuntu 24.04 ARM64 y sustituye la IP
de ejemplo por tu propia IPv4. El único tamaño probado como objetivo de diseño
es `t4g.small`: otros tamaños permitidos requieren una AMI de su arquitectura,
una imagen de aplicación compatible y volver a validar el presupuesto de RAM.

```bash
SSH_CIDR=203.0.113.10/32 # Sustituir, no usar esta dirección de ejemplo.
aws cloudformation deploy --profile agendapro --region us-east-2 \
  --stack-name agendapro-free-tier \
  --template-file Desarrollo/deploy/aws/agendapro-free-tier.yaml \
  --parameter-overrides KeyPairName=agendapro SshCidr="$SSH_CIDR" \
                        ImageId="$IMAGE_ID" InstanceType=t4g.small

aws cloudformation describe-stacks --profile agendapro --region us-east-2 \
  --stack-name agendapro-free-tier --query 'Stacks[0].Outputs' --output table
```

Usa la salida `SshCommand` con la clave del operador y sigue la
[guía de producción](../../docs/despliegue-produccion.md). Solo esa IPv4
tiene acceso SSH; no lo abras a Internet para conectar el runner hospedado.

## Despliegue automático del API

Instala los archivos de despliegue y configura la VM según la
[guía del pipeline](../../docs/pipeline-ci-cd.md#configuración-única-de-la-vm).
Cuando pasa la CI en `main`, Actions publica la imagen ARM64 en GHCR sin SSH.
La VM consulta el registro cada cinco minutos; `deploy.sh` verifica la salud
del API y el timer ejecuta el smoke test si se han configurado ambas URL.
Si una comprobación falla, se intenta volver a la etiqueta anterior si existe.

**Una sola vez, después de la primera publicación:** el propietario debe hacer
público el paquete `softwareii/api` (**Package settings → Change visibility**) o
autenticar a root en la VM con `sudo docker login ghcr.io` y un token
`read:packages`.

Consulta los logs con `sudo journalctl -u agendapro-auto-deploy`. Después de
corregir un fallo, elimina `/opt/agendapro/state/failed_tag` para reintentar la
etiqueta en el próximo ciclo. No habilites la vía SSH de Actions en paralelo
con el timer.

## Costo

Objetivo: **USD 0 de desembolso**, solo bajo Free plan confirmado y mientras
duren sus créditos o sus seis meses, lo que ocurra primero. Consulta la
[elegibilidad de instancias EC2](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/ec2-free-tier-usage.html)
y las [tarifas On-Demand de EC2](https://aws.amazon.com/ec2/pricing/on-demand/).
La tarifa de cómputo de `t4g.small` y la de gp3 en Ohio no se estiman aquí;
verifica ambas con las tarifas regionales. No dependas de [promociones
temporales de T4g](https://aws.amazon.com/ec2/instance-types/t4/). El stack usa una IPv4 pública (tarifa de lista:
[USD 0,005/h](https://aws.amazon.com/vpc/pricing/), esté en uso o no), un único
volumen gp3 de 20 GiB y [créditos de CPU en modo estándar](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/burstable-performance-instances-standard-mode.html)
para evitar cargos por créditos excedentes. Al agotarlos, baja el rendimiento
de CPU. No se crean NAT Gateway, Load Balancer, RDS, volúmenes adicionales,
monitorización detallada ni VPC endpoints.

## Retirar el stack

Antes de eliminarlo o reemplazar la instancia, descarga un respaldo PostgreSQL
fuera de la VM y verifica que restaura. El volumen raíz (incluido Docker y sus
volúmenes locales) se **elimina** al terminar la instancia. No esperes a que
caduque el plan para sacar tus datos.

```bash
aws cloudformation delete-stack --profile agendapro --region us-east-2 \
  --stack-name agendapro-free-tier
aws cloudformation wait stack-delete-complete --profile agendapro --region us-east-2 \
  --stack-name agendapro-free-tier
```
