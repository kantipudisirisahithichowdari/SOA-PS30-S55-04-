variable "aws_region" {
  description = "AWS region for VoyageCraft deployment"
  type        = string
  default     = "ap-south-1"
}

variable "ami_id" {
  description = "Ubuntu AMI ID for the configured AWS region"
  type        = string
}

variable "project_name" {
  description = "Project prefix for AWS resources"
  type        = string
  default     = "voyagecraft"
}

variable "instance_type" {
  description = "EC2 instance type capable of running Docker Compose microservices"
  type        = string
  default     = "t3.medium"
}

variable "key_name" {
  description = "Optional EC2 SSH key pair name"
  type        = string
  default     = ""
}

variable "ssh_cidr" {
  description = "Optional CIDR block allowed for SSH; leave empty to disable SSH ingress"
  type        = string
  default     = ""
}

variable "repo_url" {
  description = "Git repository URL containing docker-compose.yml"
  type        = string
  default     = "https://github.com/kantipudisirisahithichowdari/VoyageCraft-Travel-Reservation-Platform.git"
}

variable "db_password" {
  description = "PostgreSQL password injected into Docker Compose"
  type        = string
  sensitive   = true
}

variable "jwt_secret" {
  description = "JWT signing secret injected into microservices"
  type        = string
  sensitive   = true
}

variable "service_token" {
  description = "Shared secret for internal service-to-service mutations"
  type        = string
  sensitive   = true
}

