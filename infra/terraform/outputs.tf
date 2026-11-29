output "instance_public_ip" {
  description = "Public IP address of the deployed VoyageCraft server"
  value       = aws_instance.voyagecraft_host.public_ip
}

output "frontend_url" {
  description = "Accessible URL for VoyageCraft Web UI"
  value       = "http://${aws_instance.voyagecraft_host.public_ip}:3000"
}

output "api_gateway_url" {
  description = "Accessible API path proxied through the public frontend"
  value       = "http://${aws_instance.voyagecraft_host.public_ip}:3000/api"
}

output "eureka_dashboard_access" {
  description = "Eureka is private to the host; create an SSH tunnel to localhost:8761 if needed"
  value       = "Private to Docker network; SSH tunnel target: localhost:8761"
}

